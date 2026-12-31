// Firmware export works entirely on numeric parameters. Never splice column names,
// user expressions or arbitrary target strings into executable source.
const LabFirmware = (() => {
  'use strict';
  const f = Math.fround, abs = Math.abs, finite = Number.isFinite;
  const fail = (de,en) => { throw new RangeError(de+' / '+en); };
  const requireModel = ok => {
    if (!ok) fail('Kennlinie oder Einstellungen ungültig','Invalid curve or settings');
  };
  const requireRange = ok => {
    if (!ok) fail('Wertebereich oder Auflösung ungeeignet','Range or precision not representable');
  };
  const maximum = a => a.reduce((v,n) => Math.max(v,abs(n)),0);
  const increasing = a => a.every((v,i) => !i || v>a[i-1]);
  const numbers = a => Array.isArray(a) && a.length<=2048 && Array.from(a).every(finite);
  const round = x => Math.sign(x)*Math.round(abs(x));
  // Leave two sign/headroom bits. Differences of two encoded knots fit
  // comfortably in int32, their product in int64. Ties round away from zero.
  function shift(maxAbs) {
    if (!maxAbs) return 0;
    requireRange(finite(maxAbs));
    const s = 29-Math.ceil(Math.log2(maxAbs));
    requireRange(s>=-95 && s<=95);
    return s;
  }
  function encoded(x,s) {
    const n=round(x*2**s);
    requireRange(abs(n)<=2**29);
    return n;
  }
  function binary32(n) {
    const value=f(n);
    requireRange(finite(value) && (!n || abs(value)>=2**-126));
    return value;
  }
  // Compute the exact rounded quotient, even when the product has >53 bits.
  function mulDiv(a,b,d) {
    const n=BigInt(abs(a))*BigInt(abs(b)), divisor=BigInt(d);
    return Math.sign(a)*Math.sign(b)*Number((n+divisor/2n)/divisor);
  }
  function bracket(xs,x) {
    let i=0, j=xs.length-1;
    while (j-i>1) {
      const k=(i+j)>>>1;
      if (x<xs[k]) j=k; else i=k;
    }
    return i;
  }
  function clamp(v,a,b) {
    return finite(v) ? Math.min(Math.max(a,b),Math.max(Math.min(a,b),v)) : NaN;
  }
  function reference(m,x) {
    if (m.kind==='poly') {
      const z=(x-m.center)/m.scale;
      return m.coeff.reduceRight((s,c)=>s*z+c);
    }
    const i=bracket(m.xs,x),a=m.ys[i],b=m.ys[i+1];
    if (x===m.xs[i]) return a;
    if (x===m.xs[i+1]) return b;
    const t=(x-m.xs[i])/(m.xs[i+1]-m.xs[i]);
    return clamp(m.kind==='log' && a>0 && b>0 ?
      Math.exp(Math.log(a)+t*(Math.log(b)-Math.log(a))) : a+t*(b-a),a,b);
  }

  // A fixed-point target needs neither a logarithm nor an exponential. Add
  // samples where log(y) changes most, retaining every original knot.
  function logSegments(m,sx) {
    const xs=[],ys=[],extra=[];
    let total=0;
    for (let i=1;i<m.xs.length;i++) {
      const a=m.ys[i-1],b=m.ys[i];
      const count=a>0&&b>0 ? Math.floor(abs(Math.log(b)-Math.log(a))*64) : 0;
      total+=count;
      extra.push(count);
    }
    const factor=Math.min(1,(2048-m.xs.length)/(total||1));
    for (let i=0;i<extra.length;i++) {
      const lo=encoded(m.xs[i],sx),hi=encoded(m.xs[i+1],sx);
      requireRange(hi>lo);
      xs.push(lo);ys.push(m.ys[i]);
      const n=Math.min(hi-lo,1+Math.floor(extra[i]*factor));
      for (let k=1;k<n;k++) {
        const q=lo+round((hi-lo)*k/n);
        xs.push(q);ys.push(reference(m,q*2**-sx));
      }
    }
    xs.push(encoded(m.max,sx));ys.push(m.ys.at(-1));
    return {xs,ys};
  }
  function compile(m,opt={}) {
    const {mode='float',target='arduino',absolute=0,relative=0}=opt;
    requireModel(['float','fixed'].includes(mode) && ['arduino','esp32','stm32'].includes(target)
      && [absolute,relative].every(v=>finite(v)&&v>=0) && m && m.valid!==false
      && finite(m.min) && finite(m.max) && m.min<m.max && finite(m.max-m.min));
    const poly=m.kind==='poly',fixed=mode==='fixed';
    if (poly) {
      requireModel(finite(m.center) && finite(m.scale) && m.scale>0 &&
        numbers(m.coeff) && m.coeff.length>=2 && m.coeff.length<=9);
    } else {
      requireModel(['linear','log'].includes(m.kind) && numbers(m.xs) && numbers(m.ys) &&
        m.xs.length===m.ys.length && increasing(m.xs) && m.xs[0]===m.min && m.xs.at(-1)===m.max);
    }
    const sx=fixed ? shift(maximum(poly?[m.min,m.max,m.center,m.scale]:[m.min,m.max])) : 0;
    const input=x=>fixed ? encoded(x,sx) : binary32(x);
    const min=input(m.min),max=input(m.max);
    requireRange(min<max && (fixed || finite(f(max-min))));
    const p={mode,target,fixed,poly,min,max,sx,sy:0,relative,absolute,log:!fixed && m.kind==='log'};
    if (poly) {
      p.center=input(m.center);p.scale=input(m.scale);
      requireRange(p.scale>0);
      if (fixed) {
        const maxZ=Math.max(abs(min-p.center),abs(max-p.center))/p.scale;
        p.unit=2**Math.max(0,Math.min(29,shift(maxZ)));
        const z=mulDiv(Math.max(abs(min-p.center),abs(max-p.center)),p.unit,p.scale);
        requireRange(z<=2147483647);
        const bound=m.coeff.reduceRight((s,c)=>s*Math.max(1,z/p.unit)+abs(c),0);
        p.sy=shift(bound);
      }
      p.coeff=m.coeff.map(y=>fixed ? encoded(y,p.sy) : binary32(y));
    } else {
      const table=fixed && m.kind==='log' ? logSegments(m,sx) : {xs:m.xs.map(input),ys:m.ys};
      if (fixed) p.sy=shift(maximum(table.ys));
      p.xs=table.xs;
      p.ys=table.ys.map(y=>fixed ? encoded(y,p.sy) : binary32(y));
      requireRange(increasing(p.xs));
    }
    return p;
  }
  // Mirror the emitted evaluation order, including narrowing at each operation.
  function raw(p,x) {
    if (p.poly) {
      const z=p.fixed ? mulDiv(x-p.center,p.unit,p.scale) : f(f(x-p.center)/p.scale);
      let value=p.coeff.at(-1);
      for (let i=p.coeff.length-2;i>=0;i--) {
        value=p.fixed ? mulDiv(value,z,p.unit)+p.coeff[i] : f(f(value*z)+p.coeff[i]);
        if (!finite(value) || (p.fixed && (value< -2147483648 || value>2147483647))) return NaN;
      }
      return value;
    }
    const i=bracket(p.xs,x),a=p.ys[i],b=p.ys[i+1];
    if (x===p.xs[i]) return a;
    if (x===p.xs[i+1]) return b;
    const dx=x-p.xs[i],width=p.xs[i+1]-p.xs[i];
    if (p.fixed) return a+mulDiv(dx,b-a,width);
    const w=f(f(dx)/f(width));
    if (p.log && a>0 && b>0) {
      const l=f(Math.log(a)),r=f(Math.log(b));
      return clamp(f(Math.exp(f(l+f(w*f(r-l))))),a,b);
    }
    return clamp(f(a+f(w*f(b-a))),a,b);
  }
  function apply(m,p,x) {
    if (!finite(x) || x<m.min || x>m.max) return NaN;
    const out=raw(p,p.fixed ? encoded(x,p.sx) : f(x));
    return finite(out) ? out*2**-p.sy : NaN;
  }

  function analyze(m,rows,opt) {
    const p=compile(m,opt);
    let maxError=0,maxDrift=0,n=0,missing=0,violations=0,norm=0,probeFailures=0;
    const probes=new Set([m.min,m.max]);
    for (let j=1;j<256;j++) probes.add(m.min+(m.max-m.min)*(j/256));
    if (!p.poly) {
      for (let i=0;i<m.xs.length;i++) {
        probes.add(m.xs[i]);
        if (i) probes.add(m.xs[i-1]+(m.xs[i]-m.xs[i-1])/2);
      }
      if (p.fixed && m.kind==='log') {
        for (let i=1;i<p.xs.length;i++) {
          const x=(p.xs[i-1]+p.xs[i])*(2**-p.sx/2);
          if (x>=m.min && x<=m.max) probes.add(x);
        }
      }
    }
    for (const [x,y] of rows) {
      const result=apply(m,p,x);
      if (!finite(result) || !finite(y)) {missing++;continue}
      probes.add(x);
      const error=abs(result-y);
      n++;
      norm=Math.hypot(norm,error);
      maxError=Math.max(maxError,error);
      if (error>p.absolute+p.relative*abs(y)) violations++;
    }
    for (const x of probes) {
      const drift=abs(apply(m,p,x)-reference(m,x));
      if (!finite(drift)) probeFailures++;
      else maxDrift=Math.max(maxDrift,drift);
    }
    const knots=p.poly?0:p.xs.length;
    return {
      mode:p.mode,target:p.target,
      xStep:p.fixed?2**-p.sx:null, yStep:p.fixed?2**-p.sy:null,
      maxDrift:probeFailures ? null : maxDrift,probes:probes.size,probeFailures,
      n,missing,violations:p.absolute||p.relative?violations:null,maxError:n?maxError:null,rmse:n?norm/Math.sqrt(n):null,
      knots,bytes:4*(p.poly?4+p.coeff.length:2+2*knots),
      operations:p.poly ? (p.fixed?3:2)+2*(p.coeff.length-1)+(p.fixed?p.coeff.length-1:0) : 6,
      comparisons:p.poly?0:Math.ceil(Math.log2(knots-1)),transcendentals:p.log?3:0
    };
  }

  // Emit typed literals for both 16-bit-int and 32-bit-int toolchains.
  function literal(p,x) {
    requireRange(finite(x));
    return p.fixed ? `(${x}L)` : `(${x.toExponential(8)}f)`;
  }
  function declaration(p,key,values) {
    const lines=[];
    for (let i=0;i<values.length;i+=6) lines.push('    '+values.slice(i,i+6).map(x=>literal(p,x)).join(', '));
    return `static const calibration_value_t ${key}[] CAL_STORAGE = {
${lines.join(',\n')}
};`;
  }
  const intMath=`/* d is positive. The largest product is 2^62. */
static inline int64_t cal_div(int64_t n, int64_t d) {
    return n >= 0 ? (n + d / 2) / d : -((-n + d / 2) / d);
}`;
  const floatMath=`/* Keep the product separate from the addition even on FMA-capable targets. */
static inline float cal_product(float a, float b) {
    volatile float result = a * b;
    return result;
}`;
  function polynomial(p) {
    const start=p.coeff.length-1, center=literal(p,p.center), scale=literal(p,p.scale);
    if (p.fixed) return `
    const int64_t z = cal_div(((int64_t)x - ${center}) * ${p.unit}L, ${scale});
    if (z < INT32_MIN || z > INT32_MAX) return CAL_NUMERIC;
    int64_t v = cal_get(cal_c, ${start});
    for (int i = ${start-1}; i >= 0; --i) {
        v = cal_div(v * z, ${p.unit}L) + cal_get(cal_c, (uint16_t)i);
        if (v < INT32_MIN || v > INT32_MAX) return CAL_NUMERIC;
    }`;
    return `
    const float z = (x - ${center}) / ${scale};
    float v = cal_get(cal_c, ${start});
    for (int i = ${start-1}; i >= 0; --i) {
        v = cal_product(v, z) + cal_get(cal_c, (uint16_t)i);
    }
    if (!isfinite(v)) return CAL_NUMERIC;`;
  }
  function table(p) {
    const blend=p.fixed ? `
    const int64_t v = a + cal_div(((int64_t)x - left) * ((int64_t)b - a), (int64_t)right - left);
    if (v < INT32_MIN || v > INT32_MAX) return CAL_NUMERIC;` : `
    const float w = (x - left) / (right - left);${p.log ? `
    float v;
    if (a > 0.0f && b > 0.0f) {
        const float u = logf(a);
        v = expf(u + cal_product(w, logf(b) - u));
    } else {
        v = a + cal_product(w, b - a);
    }` : `
    float v = a + cal_product(w, b - a);`}
    if (!isfinite(v)) return CAL_NUMERIC;
    if (v < (a < b ? a : b)) v = a < b ? a : b;
    if (v > (a > b ? a : b)) v = a > b ? a : b;`;
    return `
    uint16_t lo = 0, hi = ${p.xs.length-1};
    while (hi - lo > 1) {
        const uint16_t mid = (uint16_t)((hi + lo) / 2);
        if (x < cal_get(cal_x, mid)) hi = mid;
        else lo = mid;
    }
    const calibration_value_t left = cal_get(cal_x, lo), right = cal_get(cal_x, hi);
    const calibration_value_t a = cal_get(cal_y, lo), b = cal_get(cal_y, hi);
    if (x == left) { *out = a; return CAL_OK; }
    if (x == right) { *out = b; return CAL_OK; }${blend}`;
  }
  function header(p) {
    const values=p.poly ? declaration(p,'cal_c',p.coeff) :
      declaration(p,'cal_x',p.xs)+'\n'+declaration(p,'cal_y',p.ys);
    return `/* Regelsuche Formellabor. Include once per translation unit.
 * Reject out-of-range readings before encoding. Do not use fast-math.
 * ${p.fixed?'Raw input and output equal physical value times 2^SHIFT, nearest, ties away from zero.':'Input and output are binary32 in the units of the fit.'}
 */
#ifndef REGELSUCHE_CALIBRATION_H
#define REGELSUCHE_CALIBRATION_H
#include <stdint.h>
${p.fixed ? `#define CAL_INPUT_SHIFT (${p.sx})
#define CAL_OUTPUT_SHIFT (${p.sy})` : `#include <math.h>
#include <float.h>
#if FLT_RADIX != 2 || FLT_MANT_DIG != 24 || FLT_MAX_EXP != 128
#error Expected binary32 float
#endif`}
typedef ${p.fixed?'int32_t':'float'} calibration_value_t;
enum { CAL_OK = 0, CAL_RANGE = 1, CAL_NUMERIC = 2, CAL_NULL = 3, CAL_IO = 4 };
#define CAL_MIN ${literal(p,p.min)}
#define CAL_MAX ${literal(p,p.max)}

#ifdef __AVR__
#include <avr/pgmspace.h>
#define CAL_STORAGE PROGMEM
static inline calibration_value_t cal_get(const calibration_value_t *data, uint16_t i) {
    calibration_value_t value;
    memcpy_P(&value, data + i, sizeof(value));
    return value;
}
#else
#define CAL_STORAGE
static inline calibration_value_t cal_get(const calibration_value_t *data, uint16_t i) {
    return data[i];
}
#endif

${values}
#undef CAL_STORAGE
${p.fixed?intMath:floatMath}

/* On error the caller's output is left unchanged. */
static inline int calibration_eval(calibration_value_t x, calibration_value_t *out) {
    if (!out) return CAL_NULL;
    if (!(x >= CAL_MIN && x <= CAL_MAX)) return CAL_RANGE;${p.poly ? polynomial(p) : table(p)}
    *out = (calibration_value_t)v;
    return CAL_OK;
}
#endif
`;
  }
  function adapter(m,p) {
    // Limit the raw count BEFORE conversion, including on a rounded endpoint.
    const bottom=Math.max(0,Math.ceil(m.min)),top=Math.min(4294967295,Math.floor(m.max));
    let convert;
    if (bottom>top) convert='    (void)raw; (void)out; return CAL_RANGE;';
    else {
      const guards=[];
      if (bottom>0) guards.push('raw < '+bottom+'UL');
      if (top<4294967295) guards.push('raw > '+top+'UL');
      const check=guards.length?'    if ('+guards.join(' || ')+') return CAL_RANGE;\n':'';
      let code='(float)raw';
      if (p.fixed) {
        if (p.sx>29) code='0'; // The only nonnegative integer in this domain is zero.
        else if (p.sx>=0) code=`(int32_t)((uint64_t)raw << ${p.sx})`;
        else if (p.sx< -32) code='0';
        else code=`(int32_t)cal_div((int64_t)raw, INT64_C(1) << ${-p.sx})`;
      }
      convert=check+(code==='0'&&!guards.length?'    (void)raw;\n':'')+
        `    return calibration_eval(${code}, out);`;
    }
    const api={
      arduino:`#include <Arduino.h>
static inline int calibration_read(uint8_t pin, calibration_value_t *out) {
    const int raw = analogRead(pin);
    return raw < 0 ? CAL_IO : calibration_adc((uint32_t)raw, out);
}`,
      esp32:`/* ESP-IDF 5. Configure the unit, channel and attenuation before calling. */
#include "esp_adc/adc_oneshot.h"
static inline int calibration_read(adc_oneshot_unit_handle_t unit, adc_channel_t channel,
                                   calibration_value_t *out) {
    int raw;
    if (adc_oneshot_read(unit, channel, &raw) != ESP_OK || raw < 0) return CAL_IO;
    return calibration_adc((uint32_t)raw, out);
}`,
      stm32:`/* STM32Cube HAL, single conversion, one configured channel. */
#include "main.h"
static inline int calibration_read(ADC_HandleTypeDef *adc, uint32_t timeout_ms,
                                   calibration_value_t *out) {
    if (HAL_ADC_Start(adc) != HAL_OK) return CAL_IO;
    if (HAL_ADC_PollForConversion(adc, timeout_ms) != HAL_OK) {
        (void)HAL_ADC_Stop(adc);
        return CAL_IO;
    }
    const uint32_t raw = HAL_ADC_GetValue(adc);
    if (HAL_ADC_Stop(adc) != HAL_OK) return CAL_IO;
    return calibration_adc(raw, out);
}`
    };
    return `/* For calibration on raw ADC COUNTS ONLY. Use the same reference and resolution. */
#ifndef REGELSUCHE_CALIBRATION_ADAPTER_H
#define REGELSUCHE_CALIBRATION_ADAPTER_H
#include "calibration.h"
static inline int calibration_adc(uint32_t raw, calibration_value_t *out) {
${convert}
}
${api[p.target]}
#endif
`;
  }
  function tests(p) {
    const inputs=new Set([p.min,p.max]);
    for (let i=1;i<17;i++) {
      const x=p.min+(p.max-p.min)*(i/17);
      inputs.add(p.fixed?round(x):f(x));
    }
    if (p.xs) {
      for (let i=0;i<p.xs.length;i+=Math.max(1,Math.ceil(p.xs.length/12))) inputs.add(p.xs[i]);
    }
    const checks=Array.from(inputs,x=> {
      const y=raw(p,x);
      requireRange(finite(y));
      return `    if (!matches(${literal(p,x)}, ${literal(p,y)})) return 1;`;
    });
    const outside=(p.fixed?['INT32_MIN','INT32_MAX']:['NAN','-INFINITY','INFINITY']).map(x=>
      `    if (calibration_eval(${x}, &v) != CAL_RANGE || v != 1) return 1;`);
    return `/* Arithmetic regression vectors against the Formellabor emulator.
 * cc -std=c11 -O2 -ffp-contract=off calibration_test.c -lm -o check && ./check
 */
#include "calibration.h"

static int matches(calibration_value_t x, calibration_value_t expected) {
    calibration_value_t v;
    if (calibration_eval(x, &v) != CAL_OK) return 0;
    return ${p.fixed?'v == expected':`fabsf(v - expected) <= ${p.log?'0.00005f':'0.000001f'} * fabsf(expected) + FLT_MIN`};
}
int calibration_test(void) {
    calibration_value_t v = 1;
    if (calibration_eval(CAL_MIN, 0) != CAL_NULL) return 1;
${outside.join('\n')}
${checks.join('\n')}
    return 0;
}
#ifndef CAL_NO_MAIN
int main(void) { return calibration_test(); }
#endif
`;
  }
  function generate(model,opt) {
    const p=compile(model,opt);
    return {header:header(p),adapter:adapter(model,p),tests:tests(p)};
  }
  return Object.freeze({generate,analyze,evaluate:(m,x,opt)=>apply(m,compile(m,opt),x)});
})();
if (typeof module!=='undefined' && module.exports) module.exports=LabFirmware;
