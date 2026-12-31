// The same bounded language is used for fitted models, local discovery and round trips.
// No source evaluation, HTML interpolation or user-supplied identifiers.
const LabFormula = (() => {
  'use strict';
  const unary = new Set(['sin','cos','tan','tanh','atan','sign','exp','log','abs','sqrt']);
  const priority = {'+':1, '-':1, '*':2, '/':2, '^':3};
  const named = {pi:Math.PI, e:Math.E, sqrt2:Math.SQRT2};
  const variable = index => ({op:'var', index});
  const number = value => ({op:'num', value});
  const call = (op, ...args) => ({op, args});
  const own = (map, key) => Object.prototype.hasOwnProperty.call(map, key);
  const invalid = () => { throw new RangeError('Invalid or oversized formula'); };

  // Rebuild JSON from an allow-list. Even the renderer never forwards an unknown token.
  function checked(root, restore = false) {
    let count = 0;
    function visit(node, depth) {
      if (++count > 1024 || depth > 64 || !node || typeof node.op !== 'string') invalid();
      const {op, args, index} = node;
      if (op === 'var' && Number.isInteger(index) && index >= 0 && index < 16) return variable(index);
      if (op === 'num') {
        const value = restore && node.value === '-0' ? -0 : node.value;
        if (!Number.isFinite(value)) invalid();
        if (typeof node.constant === 'string' && own(named, node.constant) && named[node.constant] === value)
          return {...number(value), constant:node.constant};
        return number(value);
      }
      const arity = unary.has(op) ? 1 : own(priority, op) ? 2 : 0;
      if (!arity || !Array.isArray(args) || args.length !== arity) invalid();
      return call(op, ...args.map(child => visit(child, depth + 1)));
    }
    return visit(root, 0);
  }

  function parse(source) {
    if (typeof source !== 'string' || source.length > 32768) invalid();
    const token = /\s+|(?:\d+\.?\d*|\.\d+)(?:[eE][+-]?\d+)?|[a-zA-Z]\w*|\*\*|[()+*/^,-]/y;
    const tokens = [];
    let pos = 0;
    while (pos < source.length) {
      const match = token.exec(source);
      if (!match || tokens.length > 6000) invalid();
      pos = token.lastIndex;
      if (match[0].trim()) tokens.push(match[0] === '**' ? '^' : match[0]);
    }
    let at = 0;
    function expect(symbol) { if (tokens[at++] !== symbol) invalid(); }
    function expression(min, depth) {
      if (depth > 160) invalid();
      const item = tokens[at++];
      let left;
      if (item === '(') {
        left = expression(1, depth + 1);
        expect(')');
      } else if (item === '-' || item === '+') {
        const child = expression(3, depth + 1);
        left = item === '+' ? child : child.op === 'num' && !child.constant
          ? number(-child.value) : call('*', number(-1), child);
      } else if (item && /^[.0-9]/.test(item)) {
        const value = Number(item);
        if (!Number.isFinite(value) || (value === 0 && /[1-9]/.test(item.split(/[eE]/)[0]))) invalid();
        left = number(value);
      } else if (/^x(?:[0-9]|1[0-5])$/.test(item)) {
        left = variable(Number(item.slice(1)));
      } else if (own(named, item)) {
        left = {...number(named[item]), constant:item};
      } else {
        const fn = item === 'ln' ? 'log' : item;
        if (fn !== 'pow' && !unary.has(fn)) invalid();
        expect('(');
        const first = expression(1, depth + 1);
        if (fn === 'pow') {
          expect(',');
          left = call('^', first, expression(1, depth + 1));
        } else left = call(fn, first);
        expect(')');
      }
      while (own(priority, tokens[at]) && priority[tokens[at]] >= min) {
        const op = tokens[at++];
        const rhs = expression(priority[op] + (op === '^' ? 0 : 1), depth + 1);
        left = call(op, left, rhs);
      }
      return left;
    }
    const root = expression(1, 0);
    if (at !== tokens.length) invalid();
    return checked(root);
  }

  function fromJSON(encoded) {
    if (typeof encoded !== 'string' || encoded.length > 131072) invalid();
    const doc = JSON.parse(encoded);
    if (doc?.schema !== 'regelsuche.formula/1') invalid();
    return checked(doc.tree, true);
  }

  function evaluate(node, row) {
    const {op, args} = node;
    if (op === 'num') return node.value;
    if (op === 'var') return row[node.index] ?? NaN;
    const a = evaluate(args[0], row);
    if (unary.has(op)) return Math[op](a);
    const b = evaluate(args[1], row);
    switch (op) {
      case '+': return a + b;
      case '-': return a - b;
      case '*': return a * b;
      case '/': return a / b;
      case '^': return Math.pow(a, b);
      default: return NaN;
    }
  }

  const size = t => 1 + (t.args || []).reduce((n, a) => n + size(a), 0);
  const inputs = t => t.op === 'var' ? t.index + 1 : Math.max(0, ...(t.args || []).map(inputs));
  const formats = Object.freeze({
    text:'Text', latex:'LaTeX', mathml:'MathML',
    excelDE:'Excel (DE)', excel:'Excel (EN)', calcDE:'LibreOffice Calc (DE)', calc:'LibreOffice Calc (EN)',
    python:'Python', numpy:'NumPy', sympy:'SymPy', java:'Java', js:'JavaScript', c:'C / C++',
    matlab:'MATLAB / Octave', r:'R', mathematica:'Mathematica', maple:'Maple', json:'JSON'
  });
  const sheet = id => ['excelDE','excel','calcDE','calc'].includes(id);

  function hint(id, lang = 'de') {
    const l = (de,en) => lang === 'en' ? en : de;
    if (sheet(id)) return l('Eingaben ab A2, B2, … in Modellreihenfolge. Die Tabellenkalkulation kann Zahlen runden.',
      'Inputs in model order starting at A2, B2, … The spreadsheet may round coefficients.');
    if (id === 'json') return l('Versionierter Formelbaum ohne Messwerte.', 'Versioned formula tree without measurements.');
    const before = {python:'import math', numpy:'import numpy as np', sympy:'import sympy as sp',
      java:'double', c:'#include <math.h> · double', js:'Number'};
    return (before[id] ? before[id] + ' · ' : '') +
      l('Eingaben x0, x1, … in Modellreihenfolge. Winkel im Bogenmaß.', 'Inputs x0, x1, … in model order. Angles in radians.');
  }

  function numeric(node, id) {
    const {value, constant} = node;
    if (constant && id === 'text') return constant;
    if (constant && id === 'sympy') return {pi:'sp.pi',e:'sp.E',sqrt2:'sp.sqrt(2)'}[constant];
    if (constant && id === 'mathematica') return {pi:'Pi',e:'E',sqrt2:'Sqrt[2]'}[constant];
    if (constant && id === 'maple') return {pi:'Pi',e:'exp(1)',sqrt2:'sqrt(2)'}[constant];
    if (constant && id === 'latex') return {pi:'\\pi',e:'\\mathrm{e}',sqrt2:'\\sqrt{2}'}[constant];
    const negative = value < 0 || Object.is(value, -0);
    let [base, exponent] = Math.abs(value).toString().split('e');
    if (['java','c','python','numpy','sympy','matlab','mathematica','maple'].includes(id) && !base.includes('.'))
      base += '.0';
    if (id === 'mathml') {
      const digits = '<mn>' + base + '</mn>';
      const absolute = exponent ? '<mrow>' + digits + '<mo>×</mo><msup><mn>10</mn><mn>' + Number(exponent) + '</mn></msup></mrow>' : digits;
      return negative ? '<mrow><mo>(</mo><mo>−</mo>' + absolute + '<mo>)</mo></mrow>' : absolute;
    }
    if (id.endsWith('DE')) base = base.replace('.', ',');
    if (exponent) {
      if (id === 'latex') base = '\\left(' + base + '\\times 10^{' + Number(exponent) + '}\\right)';
      else base += (id === 'mathematica' ? '*^' : 'E') + Number(exponent);
    }
    return negative ? '(-' + base + ')' : base;
  }

  function typeset(op, a, b, id) {
    if (id === 'mathml') {
      if (op === '/') return '<mfrac>' + a + b + '</mfrac>';
      if (op === '^') return '<msup><mrow><mo>(</mo>' + a + '<mo>)</mo></mrow>' + b + '</msup>';
      if (op === 'sqrt') return '<msqrt>' + a + '</msqrt>';
      if (unary.has(op)) return '<mrow><mi>' + (op === 'log' ? 'ln' : op) + '</mi><mo>(</mo>' + a + '<mo>)</mo></mrow>';
      return '<mrow><mo>(</mo>' + a + '<mo>' + (op === '*' ? '·' : op) + '</mo>' + b + '<mo>)</mo></mrow>';
    }
    if (op === '/') return '\\frac{' + a + '}{' + b + '}';
    if (op === '^') return '\\left(' + a + '\\right)^{' + b + '}';
    if (op === 'sqrt') return '\\sqrt{' + a + '}';
    if (op === 'abs') return '\\left|' + a + '\\right|';
    if (unary.has(op)) {
      const cmd = {atan:'\\arctan',log:'\\ln',sign:'\\mathrm{sgn}'}[op] || '\\' + op;
      return cmd + '\\left(' + a + '\\right)';
    }
    return '\\left(' + a + (op === '*' ? ' \\cdot ' : op) + b + '\\right)';
  }

  function fn(op, a, id) {
    if (sheet(id)) {
      const translated = id.endsWith('DE') ? {sqrt:'WURZEL',sign:'VORZEICHEN',atan:'ARCTAN'} : {};
      return (translated[op] || (op === 'log' ? 'LN' : op.toUpperCase())) + '(' + a + ')';
    }
    if (id === 'mathematica') {
      const name = op === 'atan' ? 'ArcTan' : op[0].toUpperCase() + op.slice(1);
      return name + '[' + a + ']';
    }
    if (id === 'c' && op === 'sign') return '((' + a + ')==0.0?0.0:copysign(1.0,' + a + '))';
    if (id === 'python' && op === 'sign') return '(lambda v: math.copysign(1.0,v) if v else v)(' + a + ')';
    const prefix = {java:'Math.',js:'Math.',python:'math.',numpy:'np.',sympy:'sp.'}[id] || '';
    const name = {java:{sign:'signum'}, c:{abs:'fabs'}, numpy:{atan:'arctan'}, sympy:{abs:'Abs'},
      maple:{sign:'signum',atan:'arctan',log:'ln'}}[id]?.[op] || op;
    if (op === 'abs' && id === 'python') return 'abs(' + a + ')';
    return prefix + name + '(' + a + ')';
  }

  function format(root, id = 'text') {
    if (typeof id !== 'string' || !own(formats, id)) invalid();
    const tree = checked(root);
    if (id === 'json') {
      // JSON.stringify would otherwise lose the sign bit of -0.
      return JSON.stringify({schema:'regelsuche.formula/1',tree}, (_,v) => Object.is(v,-0) ? '-0' : v);
    }
    function render(t) {
      const {op, args, index} = t;
      if (op === 'num') return numeric(t, id);
      if (op === 'var') {
        if (id === 'latex') return 'x_{' + index + '}';
        if (id === 'mathml') return '<msub><mi>x</mi><mn>' + index + '</mn></msub>';
        if (sheet(id)) return String.fromCharCode(65 + index) + '2';
        return 'x' + index;
      }
      const [a,b] = args.map(render);
      if (a.length + (b?.length || 0) > 65536) invalid();
      if (id === 'latex' || id === 'mathml') return typeset(op, a, b, id);
      if (unary.has(op)) return fn(op, a, id);
      if (op === '^' && ['c','js','java','python'].includes(id))
        return (id === 'c' ? '' : id === 'python' ? 'math.' : 'Math.') + 'pow(' + a + ',' + b + ')';
      let symbol = op;
      if (op === '^' && ['numpy','sympy'].includes(id)) symbol = '**';
      if (id === 'matlab' && ['*','/','^'].includes(op)) symbol = '.' + op;
      return '(' + a + symbol + b + ')';
    }
    const output = render(tree);
    if (id === 'mathml') return '<math xmlns="http://www.w3.org/1998/Math/MathML">' + output + '</math>';
    return sheet(id) ? '=' + output : output;
  }
  // Only for algebra on smooth intervals, never for predictions or machine exports.
  // Removing a zero term here cannot extend the original domain.
  const is = (a,v) => a?.op === 'num' && a.value === v;
  const plus = (a,b) => is(a,0) ? b : is(b,0) ? a : call('+',a,b);
  const minus = (a,b) => is(b,0) ? a : call('-',a,b);
  const times = (a,b) => is(a,0) || is(b,0) ? number(0) : is(a,1) ? b : is(b,1) ? a : call('*',a,b);
  const divide = (a,b) => is(a,0) ? number(0) : is(b,1) ? a : call('/',a,b);
  const square = a => call('^',a,number(2));

  function derivative(root, index = 0) {
    if (!Number.isInteger(index) || index < 0 || index >= 16) invalid();
    function diff(t) {
      if (t.op === 'var') return number(t.index === index ? 1 : 0);
      if (t.op === 'num') return number(0);
      const [a,b] = t.args;
      const da = diff(a), db = b && diff(b);
      switch (t.op) {
        case '+': return plus(da,db);
        case '-': return minus(da,db);
        case '*': return plus(times(da,b),times(a,db));
        case '/': return is(db,0) ? divide(da,b) : divide(minus(times(da,b),times(a,db)),square(b));
        case '^':
          if (is(b,0)) return number(0);
          if (is(b,1)) return da;
          if (b.op === 'num') {
            const exponent = Number.isSafeInteger(b.value) && Number.isSafeInteger(b.value-1)
              ? number(b.value-1) : minus(b,number(1));
            return times(times(b,is(exponent,1) ? a : call('^',a,exponent)),da);
          }
          return times(t,plus(times(db,call('log',a)),divide(times(b,da),a)));
        case 'log': return divide(da,a);
        case 'exp': return times(t,da);
        case 'sin': return times(call('cos',a),da);
        case 'cos': return times(times(number(-1),call('sin',a)),da);
        case 'tan': return divide(da,square(call('cos',a)));
        case 'tanh': return times(minus(number(1),square(t)),da);
        case 'atan': return divide(da,plus(number(1),square(a)));
        case 'sqrt': return divide(da,times(number(2),t));
        case 'abs': return times(call('sign',a),da);
        case 'sign': return number(0);
        default: invalid();
      }
    }
    return checked(diff(checked(root)));
  }

  // Bounded coefficient arithmetic for descriptive, approximate polynomial diagnostics.
  function polynomial(t) {
    if (t.op === 'num') return [t.value];
    if (t.op === 'var') return [0,1];
    if (unary.has(t.op)) return null;
    const [a,b] = t.args.map(polynomial);
    if (!a || !b) return null;
    function product(p,q) {
      const c = Array(p.length+q.length-1).fill(0);
      for (let i=0; i<p.length; i++) for (let j=0; j<q.length; j++) c[i+j] += p[i]*q[j];
      return c;
    }
    let c;
    if (t.op === '+' || t.op === '-') c = Array.from({length:Math.max(a.length,b.length)},
      (_,i) => (a[i] ?? 0) + (t.op === '+' ? 1 : -1)*(b[i] ?? 0));
    else if (t.op === '*') c = product(a,b);
    else if (t.op === '/' && b.length === 1 && b[0] !== 0) c = a.map(v => v/b[0]);
    else if (t.op === '^' && t.args[1].op === 'num' && Number.isInteger(b[0]) && b[0] >= 1 && b[0] <= 8) {
      c = a;
      for (let j=1; j<b[0]; j++) c = product(c,a);
    } else return null;
    if (c.length > 9 || !c.every(Number.isFinite)) return null;
    while (c.length > 1 && c.at(-1) === 0) c.pop();
    return c;
  }

  // Roots of the polynomial or its derivatives, with cancellation-resistant quadratic solve.
  function roots(p) {
    if (!p.every(Number.isFinite)) return [];
    if (p.length === 2) return [-p[0]/p[1]].filter(Number.isFinite);
    if (p.length !== 3) return [];
    const scale = Math.max(...p.map(Math.abs));
    const [c,b,a] = p.map(v => v/scale);
    const d = b*b - 4*a*c;
    if (a === 0 || d < 0) return [];
    if (!d) return [-b/(2*a)].filter(Number.isFinite);
    const q = -0.5 * (b + (b < 0 ? -1 : 1)*Math.sqrt(d));
    const pair = [q/a,c/q];
    return pair.every(Number.isFinite) ? pair.sort((u,v)=>u-v) : [];
  }

  function primitive(t, x) {
    const p = polynomial(t);
    if (p) return p.reduce((sum,c,i) => plus(sum, times(divide(number(c),number(i+1)),
      i === 0 ? x : call('^',x,number(i+1)))),number(0));
    const [a,b] = t.args;
    if (t.op === '+' || t.op === '-') {
      const left = primitive(a,x), right = primitive(b,x);
      return left && right && call(t.op,left,right);
    }
    if (t.op === '*' || t.op === '/') {
      if (!inputs(b)) {
        const f = primitive(a,x);
        return f && call(t.op,f,b);
      }
      if (!inputs(a)) {
        if (t.op === '/') {
          const line = polynomial(b);
          if (line?.length === 2) return times(divide(a,number(line[1])),call('log',call('abs',b)));
        } else {
          const f = primitive(b,x);
          return f && times(a,f);
        }
      }
    }
    const line = polynomial(a);
    if (line?.length !== 2) return null;
    const slope = number(line[1]);
    switch (t.op) {
      case '^':
        if (b.op !== 'num') return null;
        if (is(b,-1)) return divide(call('log',call('abs',a)),slope);
        return divide(times(a,t),times(plus(b,number(1)),slope));
      case 'exp': return divide(t,slope);
      case 'sin': return divide(times(number(-1),call('cos',a)),slope);
      case 'cos': return divide(call('sin',a),slope);
      case 'log': return divide(minus(times(a,t),a),slope);
      case 'sqrt': return divide(times(number(2),times(a,t)),times(number(3),slope));
      case 'tan': return divide(times(number(-1),call('log',call('abs',call('cos',a)))),slope);
      default: return null;
    }
  }

  // Invert only single-valued chains, restricted to the range of the original model.
  function solve(tree, index, axes) {
    // Use an absent column while building the result, then rename just that symbol.
    const dest = Array.from({length:16},(_,i)=>i).find(i=>!axes.has(i));
    if (dest === undefined) return null;
    const constraints = new Set();
    function contains(node) {
      return node.op === 'var' ? node.index === index : Boolean(node.args?.some(contains));
    }
    function inverse(t,y) {
      if (t.op === 'var') return t.index === index ? y : null;
      if (t.op === 'num') return null;
      const [a,b] = t.args;
      if (!b) {
        const rule = {exp:'log',log:'exp',atan:'tan'}[t.op];
        if (rule) return inverse(a,call(rule,y));
        if (t.op === 'tanh') return inverse(a,divide(call('log',divide(plus(number(1),y),minus(number(1),y))),number(2)));
        return t.op === 'sqrt' ? inverse(a,square(y)) : null;
      }
      const left = contains(a);
      if (left === contains(b)) return null;
      const scalar = left ? b : a;
      if (t.op === '*' || t.op === '/') {
        if (inputs(scalar)) constraints.add(format(scalar)+' ≠ 0');
        else {
          const k = evaluate(scalar,[]);
          if (!Number.isFinite(k) || k === 0) return null;
        }
      }
      switch (t.op) {
        case '+': return inverse(left ? a : b,minus(y,scalar));
        case '-': return left ? inverse(a,plus(y,b)) : inverse(b,minus(a,y));
        case '*': return inverse(left ? a : b,divide(y,scalar));
        case '/': return left ? inverse(a,times(y,b)) : inverse(b,divide(a,y));
        default: return null;
      }
    }
    const f = inverse(tree,variable(dest));
    if (!f) return null;
    const value = format(f).replace(/x[0-9]+/g, name=>name === 'x'+dest ? 'y' : name);
    return 'x'+index+' = '+value + (constraints.size ? '   ('+[...constraints].join(', ')+')' : '');
  }

  function analysis(tree, lang = 'de') {
    const l = (de,en) => lang === 'en' ? en : de;
    const items = [], axes = new Set(), domain = new Set(), regular = new Set();
    function inspect(t) {
      if (t.op === 'var') axes.add(t.index);
      if (!t.args) return;
      const [a,b] = t.args;
      if (t.op === '/' && (b.op !== 'num' || !b.value)) domain.add(format(b) + ' ≠ 0');
      if (t.op === 'log') domain.add(format(a) + ' > 0');
      if (t.op === 'tan') domain.add('cos(' + format(a) + ') ≠ 0');
      if (t.op === 'sqrt') {
        domain.add(format(a) + ' ≥ 0');
        regular.add(format(a) + ' > 0');
      }
      if (t.op === 'sign' || t.op === 'abs') regular.add(format(a) + ' ≠ 0');
      if (t.op === '^') {
        if (b.op !== 'num' || !Number.isInteger(b.value))
          domain.add(format(a) + l(' > 0 (hinreichend)', ' > 0 (sufficient)'));
        else if (b.value <= 0) domain.add(format(a) + ' ≠ 0');
      }
      t.args.forEach(inspect);
    }
    inspect(checked(tree));
    items.push([l('Reelle Bereichsbedingungen','Real domain conditions'),
      [...domain].join(', ') || l('Alle reellen Eingaben','All real inputs')]);
    if (regular.size) items.push([l('Zusätzlich für Ableitungen','Additional conditions for derivatives'), [...regular].join(', ')]);
    if (size(tree) > 160) return items.concat([[l('Umformungen','Transformations'), l('Ausdruck zu groß','Expression too large')]]);
    function attempt(title, operation) {
      try {
        const result = operation();
        if (result) items.push([title,result]);
      } catch (error) {
        if (!(error instanceof RangeError)) throw error;
        items.push([title,l('Ausdruck zu groß','Expression too large')]);
      }
    }
    for (const index of [...axes].sort((a,b)=>a-b)) {
      const axis = 'x' + index;
      attempt('∂y/∂'+axis,()=>format(derivative(tree,index)));
      attempt('∂²y/∂'+axis+'²',()=>format(derivative(derivative(tree,index),index)));
      attempt(l('Aufgelöst im Wertebereich','Solved on the model range'),()=>solve(tree,index,axes));
    }
    if (axes.size !== 1) return items;
    const index = [...axes][0], axis = 'x' + index;
    attempt(l('Stammfunktion auf jedem Intervall (≈)','Antiderivative on each interval (≈)'),()=>{
      const f = primitive(tree,variable(index));
      return f && format(f) + ' + C';
    });
    const p = polynomial(tree);
    if (!p) return items;
    const short = x => String(Number(x.toPrecision(10)));
    const slope = p.slice(1).map((v,i)=>v*(i+1));
    const second = slope.slice(1).map((v,i)=>v*(i+1));
    const expanded = p.map((c,i)=>[c,i]).reverse().filter(([c])=>c!==0)
      .map(([c,i],j)=>(c<0?'−':j?' + ':'')+(i && Math.abs(c)===1?'':short(Math.abs(c)))+
        (i ? (Math.abs(c)===1?'':'·')+axis+(i>1?'^'+i:'') : '')).join('');
    items.push([l('Polynom (gerundet)','Polynomial (rounded)'),expanded || '0']);
    const zeros = roots(p);
    if (zeros.length) items.push([l('Nullstellen (≈)','Roots (≈)'),zeros.map(short).join(', ')]);
    if (p.length===3 && zeros.length) {
      const factors = zeros.length===1 ? '('+axis+' − ('+short(zeros[0])+'))²'
        : zeros.map(v=>'('+axis+' − ('+short(v)+'))').join('·');
      items.push([l('Faktorform (≈)','Factored (≈)'),short(p[2])+'·'+factors]);
    }
    for (const at of roots(slope)) {
      const curvature = second.reduceRight((s,c)=>s*at+c,0);
      const row = Array(index+1).fill(0);
      row[index] = at;
      const y = evaluate(tree,row);
      if (!Number.isFinite(y) || !Number.isFinite(curvature)) continue;
      const type = curvature === 0 ? l('Stationär','Stationary') : curvature > 0 ? 'Minimum' : 'Maximum';
      items.push([type+' (≈)',axis+' ≈ '+short(at)+', y ≈ '+short(y)]);
    }
    if (p.length===4 && second.every(Number.isFinite)) {
      for (const at of roots(second)) items.push([l('Wendestelle (≈)','Inflection point (≈)'),axis+' ≈ '+short(at)]);
    }
    if (p.length>1) {
      const end = p.at(-1)>0?'∞':'−∞';
      const start = p.length%2 ? end : end==='∞'?'−∞':'∞';
      items.push([l('Grenzwerte des Polynoms','Polynomial limits'),axis+' → −∞, y → '+start+'  ·  '+axis+' → ∞, y → '+end]);
    }
    return items;
  }
  return Object.freeze({parse, evaluate, inputs, size, format, formats, hint, fromJSON, derivative, analysis});
})();
if (typeof module !== 'undefined' && module.exports) module.exports = LabFormula;
