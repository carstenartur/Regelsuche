// node firmware_test.js             portable numeric checks
// node firmware_test.js --host      compile, execute and measure on the host
'use strict';
const assert=require('node:assert/strict');
const fs=require('node:fs');
const os=require('node:os');
const path=require('node:path');
const {execFileSync}=require('node:child_process');
const fw=require('./firmware.js');
const calibration=require('./calibration.js');

const targets=['arduino','esp32','stm32'];
const modes=['float','fixed'];
const poly={kind:'poly',min:-50,max:50,center:0,scale:50,coeff:[10,4,-3]};
const line={kind:'linear',min:-50,max:50,xs:[-50,-10,0,50],ys:[10,-12,10,35]};
const log={kind:'log',min:-50,max:50,xs:[-50,-10,0,50],ys:[0,.01,1,100]};
const raw={kind:'poly',min:0,max:1023,center:511.5,scale:511.5,coeff:[5,5]};
const source=[poly,line,log,raw];

function numeric() {
  const result=calibration.train([[0,0],[1,1],[3,9]],[[2,4]],{absolute:.01,relative:.01});
  assert.equal(result.models[result.selected].id,'quadratic');
  for (const model of [...source,...result.models.filter(m=>m.valid)]) {
    const {min,max}=model;
    const rows=Array.from({length:51},(_,i)=>{
      const x=min+(max-min)*i/50;
      return [x,calibration.evaluate(model,x)];
    });
    for (const mode of modes) {
      const o={mode,absolute:.01};
      const metrics=fw.analyze(model,rows,o);
      assert.equal(metrics.violations,0);
      assert.equal(metrics.n,rows.length);
      assert.equal(metrics.probeFailures,0);
      assert.ok(metrics.bytes>0&&metrics.maxDrift<.01);
      assert.ok(metrics.maxError<=metrics.maxDrift);
      for (const [x,y] of rows) assert.ok(Math.abs(fw.evaluate(model,x,o)-y)<.01);
      for (const x of [min-1,max+1,NaN,Infinity,-Infinity]) assert.ok(Number.isNaN(fw.evaluate(model,x,o)));
      const cases=fw.analyze(model,[[min-1,0],[max,1e9]],o);
      assert.equal(cases.missing,1);
      assert.equal(cases.violations,1);
      assert.equal(cases.n,1);
      const exported=fw.generate(model,o);
      if (mode==='fixed') {
        assert.doesNotMatch(exported.header,/float|double|logf|expf/);
        assert.ok(metrics.xStep>0 && metrics.yStep>0);
        assert.equal(metrics.transcendentals,0);
      }
    }
  }
  assert.equal(fw.analyze(log,[],{mode:'float'}).transcendentals,3);
  assert.ok(fw.analyze(log,[],{mode:'fixed'}).knots>log.xs.length);
  assert.equal(fw.analyze(line,[]).rmse,null);
  assert.equal(fw.analyze(poly,[[0,10.5]],{relative:.05}).violations,0);
  assert.equal(fw.analyze(poly,[[0,0]],{relative:.05}).violations,1);
  assert.equal(fw.analyze(poly,[[0,0]]).violations,null);
  assert.equal(fw.analyze(poly,[[0,0]],{absolute:10}).violations,0);
  // A tiny interval cannot be represented distinctly at a large offset.
  const collapse={kind:'linear',min:1e12,max:1e12+1,xs:[1e12,1e12+1],ys:[1,2]};
  for (const mode of modes) {
    for (const model of [collapse,{...line,xs:[-50,50]},{...line,xs:[-50,-10,-10,50]},
      {...poly,scale:0},{...poly,coeff:[1,NaN]},{...poly,valid:false},{...line,min:0},
      {...line,kind:'<script>'},{...line,ys:[0,1,2,'#include']}]) {
      assert.throws(()=>fw.generate(model,{mode}),RangeError);
    }
    assert.throws(()=>fw.generate(raw,{mode,target:'not-a-target'}),RangeError);
  }
  // Calibration parameters are the only user data emitted.
  assert.deepEqual(fw.generate({...raw,name:'untrusted'}),fw.generate(raw));
  assert.equal(fw.evaluate({...line,ys:[0,0,0,0]},0,{mode:'fixed'}),0);
  const tiny={...line,ys:[0,1e-12,2e-12,3e-12]};
  assert.ok(fw.analyze(tiny,[],{mode:'fixed'}).maxDrift < 1e-19);
  const gap={...line,ys:[1e15,1e15,1e15,1e15],kind:'log'};
  assert.equal(fw.evaluate(gap,47),Math.fround(1e15));
  console.log('Firmware arithmetic, export guardrails, tolerance and range checks passed.');
}

function sandbox(model,opt,fn) {
  const dir=fs.mkdtempSync(path.join(os.tmpdir(),'formellabor-'));
  const run=(cmd,args)=>execFileSync(cmd,args,{cwd:dir,timeout:30000,encoding:'utf8'}).trim();
  const write=(file,body)=>fs.writeFileSync(path.join(dir,file),body);
  try {
    const files=fw.generate(model,opt);
    write('calibration.h',files.header);
    write('calibration_adapter.h',files.adapter);
    write('calibration_test.c',files.tests);
    return fn(run,write,dir);
  } finally { fs.rmSync(dir,{recursive:true,force:true}); }
}

const flags=['-O2','-Wall','-Wextra','-Werror','-pedantic','-ffp-contract=off'];
const c=['-std=c11',...flags],cpp=['-x','c++','-std=c++11',...flags];

// A separate translation unit keeps the compiler from eliminating the calls.
// No I/O inside the measured section. All models receive an equal call count.
const driver=`#define _POSIX_C_SOURCE 200809L
#include <stdio.h>
#include <time.h>
#include "calibration.h"
int predict(calibration_value_t, calibration_value_t *);
static double now_ns(void) {
    struct timespec t;
    if (clock_gettime(CLOCK_PROCESS_CPUTIME_ID, &t)) return -1;
    return (double)t.tv_sec * 1.0e9 + (double)t.tv_nsec;
}
int main(void) {
    calibration_value_t inputs[257], output;
    for (int i = 0; i < 257; i++) {
        const int j = (i * 43) % 257;
        inputs[i] = (calibration_value_t)(((double)CAL_MIN * (256 - j) + (double)CAL_MAX * j) / 256.0);
    }
    for (int round = 0; round < 6; round++) {
        double start = now_ns();
        int failed = 0;
        for (int pass = 0; pass < 2000; pass++)
            for (int i = 0; i < 257; i++)
                failed |= predict(inputs[i], &output);
        double end = now_ns();
        if (failed || start < 0 || end <= start) return 1;
        if (round > 0) printf("%.8f\\n", (end-start)/(2000*257));
    }
    return 0;
}
`;

function benchmark(model,options={}) {
  return sandbox(model,options,(run,write,dir)=>{
    write('kernel.c',`#include "calibration.h"
int predict(calibration_value_t x, calibration_value_t *out) { return calibration_eval(x, out); }
`);
    write('driver.c',driver);
    run('cc',[...c,'-c','kernel.c']);
    run('cc',[...c,'driver.c','kernel.o','-lm','-o','timer']);
    const times=run(path.join(dir,'timer'),[]).split(/\s+/).map(Number);
    assert.ok(times.length===5&&times.every(x=>Number.isFinite(x)&&x>0));
    const sections=run('size',['-A','kernel.o']).split('\n').map(l=>l.trim().split(/\s+/));
    const size=name=>sections.filter(r=>r[0].startsWith('.'+name)).reduce((sum,r)=>sum+Number(r[1]),0);
    const codeBytes=size('text'),rodataBytes=size('rodata');
    assert.ok(codeBytes>0);
    return {mode:options.mode||'float',ns:times.slice().sort((a,b)=>a-b)[2],
      codeBytes,rodataBytes,dataBytes:size('data')+size('bss'),callsPerTrial:514000,times};
  });
}
module.exports={benchmark};

// Host stubs exercise the exact driver calls and error paths, never real hardware.
function checkAdapter(target,mode) {
  sandbox(raw,{target,mode},(run,write,dir)=>{
    const call={arduino:'calibration_read(0, &y)',esp32:'calibration_read(1, 0, &y)',
      stm32:'calibration_read(&h, 10, &y)'}[target];
    const isAvr=target==='arduino';
    if (isAvr) {
      fs.mkdirSync(path.join(dir,'avr'));
      write('avr/pgmspace.h','#include <string.h>\n#define PROGMEM\n#define memcpy_P memcpy\n');
      write('Arduino.h','static int analogRead(uint8_t pin) { (void)pin; return value; }\n');
    } else if (target==='esp32') {
      fs.mkdirSync(path.join(dir,'esp_adc'));
      write('esp_adc/adc_oneshot.h',`typedef int adc_oneshot_unit_handle_t;
typedef int adc_channel_t;
#define ESP_OK 0
static int adc_oneshot_read(int h, int ch, int *out) {
    (void)h; (void)ch; *out = value; return value < 0;
}
`);
    } else {
      write('main.h',`typedef int ADC_HandleTypeDef;
#define HAL_OK 0
static int h;
static int HAL_ADC_Start(int *adc) { (void)adc; return value == -2; }
static int HAL_ADC_PollForConversion(int *adc, uint32_t t) { (void)adc; (void)t; return value == -1; }
static uint32_t HAL_ADC_GetValue(int *adc) { (void)adc; return (uint32_t)value; }
static int HAL_ADC_Stop(int *adc) { (void)adc; return value == -3; }
`);
    }
    write('board.c',`static int value;
#include "calibration_adapter.h"
int main(void) {
    calibration_value_t y = 1;
    value = 0;
    if (${call} != CAL_OK || y != 0) return 1;
    value = 1023;
    if (${call} != CAL_OK || y != ${mode==='fixed'?'(10L << CAL_OUTPUT_SHIFT)':'10.0f'}) return 2;
    value = 1024;
    if (${call} != CAL_RANGE) return 3;
    for (value = -1; value >= ${target==='stm32'?'-3':'-1'}; --value) {
        if (${call} != CAL_IO) return 4;
    }
    if (calibration_adc(UINT32_MAX, &y) != CAL_RANGE) return 5;
    return 0;
}
`);
    run(isAvr?'g++':'cc',[...(isAvr?[...cpp,'-D__AVR__']:c),'-I.','board.c','-lm','-o','adapter']);
    run(path.join(dir,'adapter'),[]);
  });
}

function host() {
  const stress=[
    {...line,xs:[-50,-40,40,50],ys:[-1e9,1e9,-1e9,1e9]},
    {...log,min:0,max:1,xs:[0,1],ys:[1e-4,1e4]},
    {...poly,min:-1e-6,max:1e-6,scale:1e-6,coeff:[-1e5,1.9e5,-1e-3]},
    {...raw,min:0,max:0.1,scale:.1,center:.05,coeff:[-.1,.3]}
  ];
  for (const model of [...source,...stress]) {
    for (const mode of modes) sandbox(model,{mode},(run,write,dir)=>{
      for (const [compiler,args] of [['cc',c],['g++',cpp]]) {
        run(compiler,[...args,'-fsanitize=undefined','-fno-sanitize-recover=all',
          'calibration_test.c','-lm','-o','check']);
        run(path.join(dir,'check'),[]);
      }
    });
  }
  for (const target of targets) for (const mode of modes) checkAdapter(target,mode);
  console.log('Generated C11 and C++11 vectors, UBSan and six ADC adapter checks passed.');
  for (const m of source.slice(0,3)) for (const mode of modes)
    console.log(JSON.stringify({kind:m.kind,...benchmark(m,{mode})}));
}
if (require.main===module) {
  numeric();
  if (process.argv.includes('--host')) host();
}

// Object-only cross compilation needs no device SDK or host C library.
function cross() {
  const cpus=[
    ['--target=arm-none-eabi','-mthumb','-mcpu=cortex-m4'],
    ['--target=riscv32-none-elf','-march=rv32imc','-mabi=ilp32']
  ];
  for (const model of source) sandbox(model,{mode:'fixed'},(run,write)=>{
    for (const cpu of cpus) run('clang',[...cpu,...c,'-ffreestanding','-c','calibration_test.c']);
  });
  console.log('Fixed-point C11 objects compiled for Cortex-M4 and RV32IMC.');
}

// Use namespaces to compile 19 pairs of original generated files at a time.
// The withheld point is presented only to the exported evaluator.
function study() {
  const {folds,budget}=require('./calibration-study/baselines.cjs');
  const held=process.argv.includes('--held-out');
  const stable=process.argv.includes('--stable');
  const sensors=Map.groupBy(folds(held),r=>r.sensor);
  const settings={stable,cpuMillis:budget,absolute:.05,relative:0,monotone:'none'};
  const rows=[];
  for (const [sensor,entries] of sensors) {
    const dir=fs.mkdtempSync(path.join(os.tmpdir(),'formellabor-check-'));
    const write=(file,body)=>fs.writeFileSync(path.join(dir,file),body);
    try {
      const blocks=['#include <math.h>','#include <stdint.h>','#include <float.h>','#define CAL_NO_MAIN'];
      const calls=[];
      for (const {fit,selection,x} of entries) {
        const job=calibration.train(fit,selection,settings);
        const model=job.models[job.selected];
        assert.ok(model && !job.timedOut && (!stable || job.crossValidated));
        for (const mode of modes) {
          const code=fw.generate(model,{mode});
          const ns='case'+calls.length;
          fs.mkdirSync(path.join(dir,ns));
          write(ns+'/calibration.h',code.header);
          write(ns+'/calibration_test.c',code.tests);
          const sx=Number(code.header.match(/CAL_INPUT_SHIFT \((-?\d+)\)/)?.[1]||0);
          const sy=Number(code.header.match(/CAL_OUTPUT_SHIFT \((-?\d+)\)/)?.[1]||0);
          const input=mode==='float' ? Math.fround(x).toExponential(8)+'f' :
            Math.sign(x)*Math.round(Math.abs(x)*2**sx)+'L';
          const value=fw.evaluate(model,x,{mode});
          assert.ok(Number.isFinite(value));
          const output=mode==='float' ? value.toExponential(8)+'f' : (value*2**sy)+'L';
          blocks.push(`namespace ${ns} {
#include "${ns}/calibration_test.c"
int verify() { return calibration_test() || !matches(${input}, ${output}); }
}
#undef REGELSUCHE_CALIBRATION_H
#undef CAL_MIN
#undef CAL_MAX
#undef CAL_INPUT_SHIFT
#undef CAL_OUTPUT_SHIFT`);
          calls.push(`if (${ns}::verify()) return ${calls.length+1};`);
        }
      }
      blocks.push('int main() {',...calls,'return 0; }');
      write('check.cpp',blocks.join('\n')+'\n');
      execFileSync('g++',[...cpp,'check.cpp','-lm','-o','check'],{cwd:dir,timeout:60000});
      execFileSync(path.join(dir,'check'),[],{cwd:dir,timeout:10000});
      rows.push({sensor,folds:entries.length,passed:calls.length});
    } finally { fs.rmSync(dir,{recursive:true,force:true}); }
  }
  const count=held?1995:570;
  assert.equal(rows.reduce((s,r)=>s+r.passed,0),2*count);
  console.log(JSON.stringify({sensors:rows.length,folds:count,passed:2*count}));
}
if (require.main===module) {
  if (process.argv.includes('--cross')) cross();
  if (process.argv.includes('--study')) study();
}
