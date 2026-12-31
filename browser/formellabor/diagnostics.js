// Measurements are always y minus the frozen model prediction. The optional
// final test is a report partition only, never input to measurement planning.
const LabDiagnostics = (() => {
  'use strict';
  const validBound = x => Number.isFinite(x) && x >= 0;
  function mean(xs) {
    // Translating first preserves tiny differences between repeated large measurements.
    const delta = xs.reduce((sum,x) => sum + (x-xs[0]), 0);
    return Number.isFinite(delta) ? xs[0] + delta / xs.length : xs.reduce((sum,x) => sum + x / xs.length,0);
  }
  const norm = xs => xs.reduce((r, x) => Math.hypot(r, x), 0);
  const centered = xs => {
    const m = mean(xs);
    return xs.map(x => x - m);
  };
  const translator = ctx => (de, en) => ctx.lang === 'en' ? en : de;
  const formatter = ctx => {
    const fmt = new Intl.NumberFormat(ctx.lang === 'en' ? 'en-US' : 'de-DE',
      {maximumSignificantDigits: 5, useGrouping: false});
    return n => !Number.isFinite(n) ? '–' : (n !== 0 && (Math.abs(n) < 1e-4 || Math.abs(n) >= 1e6)
        ? n.toExponential(4).replace('.',ctx.lang === 'en' ? '.' : ',') : fmt.format(n));
  };

  function statistics(ctx, part) {
    const {data, selected, tolerance, uncertainty} = ctx;
    if (part === '2' && ctx.revealTest === false) return {n:0,missing:0};
    const y = [], estimates = [], errors = [], inputs = [];
    let missing = 0;
    for (let i = 0; i < data.length; i++) {
      if (selected.mask[i] !== part) continue;
      const actual = data[i].at(-1), pred = selected.pred[i];
      if (!Number.isFinite(pred) || !Number.isFinite(actual - pred)) {
        missing++;
        continue;
      }
      y.push(actual);
      estimates.push(pred);
      errors.push(actual - pred);
      inputs.push(data[i].slice(0,-1));
    }
    const n = errors.length;
    if (!n) return {n, missing};
    const abs = errors.map(Math.abs), length = norm(errors), spread = norm(centered(y));
    const s = {
      n, missing, errors, inputs, estimates,
      rmse: length / Math.sqrt(n), mae: mean(abs), bias: mean(errors),
      max: abs.reduce((a,b) => Math.max(a,b),0),
      r2: y.every(v => v === y[0]) || !spread ? null : 1 - (length / spread) ** 2,
      scale: y.reduce((a,b) => Math.max(a,Math.abs(b)),0)
    };
    if (validBound(tolerance)) {
      s.within = abs.filter(d => d <= tolerance).length;
      if (validBound(uncertainty)) {
        // For all possible y in measured y ± uncertainty, with the prediction fixed.
        s.inside = abs.filter(d => d + uncertainty <= tolerance).length;
        s.outside = abs.filter(d => d > tolerance + uncertainty).length;
        s.unclear = n - s.inside - s.outside;
      }
    }
    return s;
  }

  function correlation(a,b) {
    const x = centered(a), y = centered(b), u = norm(x), v = norm(y);
    if (!u || !v || a.every(t => t === a[0]) || b.every(t => t === b[0])) return 0;
    return x.reduce((r,t,i) => r + t/u * (y[i]/v), 0);
  }

  // Descriptive flags only. No independence, distribution or sampling rate assumed.
  function patterns(ctx, s) {
    const t = translator(ctx), hints = [];
    if (!s.n || s.missing || s.max <= 128 * Number.EPSILON * s.scale) return hints;
    const r = s.errors, abs = r.map(Math.abs);
    if (s.n >= 4 && (r.every(x => x > 0) || r.every(x => x < 0))) {
      hints.push(r[0] > 0 ? t('Alle Vorhersagen liegen zu niedrig.', 'All predictions are too low.')
        : t('Alle Vorhersagen liegen zu hoch.', 'All predictions are too high.'));
    }
    if (s.n < 8) return hints;
    if (Math.abs(correlation(r, r.map((_,i) => i))) >= .8) {
      hints.push(t('Trend in Zeilenfolge. Drift oder Bereichswechsel prüfen.',
        'Trend in row order. Check for drift or a range change.'));
    }
    if (Math.abs(correlation(abs, s.estimates)) >= .8) {
      hints.push(t('Fehlergröße variiert mit der Vorhersage. Gewichtung prüfen.',
        'Error magnitude varies with prediction. Check weighting.'));
    }
    const sorted = [...abs].sort((a,b) => a-b);
    if (s.max > 6 * sorted[Math.floor(s.n / 2)]) {
      hints.push(t('Großer Einzelfehler. Messung prüfen, bevor Werte entfernt werden.',
        'Large individual error. Check the observation before removing points.'));
    }
    const curved = s.inputs[0].findIndex((_,j) => {
      const col = centered(s.inputs.map(row => row[j]));
      return Math.abs(correlation(r, col.map(x => x*x))) >= .8;
    });
    if (curved !== -1) {
      hints.push(t('Mögliche Krümmung für ', 'Possible curvature for ') + ctx.names[curved] + '.');
    }
    if (s.n >= 12) {
      // A repeating sequence should correlate with itself and change sign within one cycle.
      for (let lag=2; lag<=Math.min(64,Math.floor(s.n/3)); lag++) {
        const at = k => correlation(r.slice(k),r.slice(0,-k));
        if (at(lag) >= .85 && at(Math.round(lag/2)) <= -.6) {
          hints.push(t('Mögliches Wiederholungsmuster nach ', 'Possible recurrence after ') +
            lag + t(' Zeilen dieser Gruppe.', ' rows of this subset.'));
          break;
        }
      }
    }
    return hints;
  }

  function repeats(ctx) {
    const groups = new Map();
    for (let i=0; i<ctx.data.length; i++) {
      const part = ctx.selected.mask[i];
      if (part !== '0' && part !== '1') continue;
      const row = ctx.data[i];
      const key = row.slice(0,-1).join(',');
      if (!groups.has(key)) groups.set(key,{y:[],part});
      const g = groups.get(key);
      g.y.push(row.at(-1));
      if (g.part !== part) g.shared = true;
    }
    let count = 0, dof = 0, pooled = 0, shared = 0;
    for (const g of groups.values()) {
      if (g.y.length < 2) continue;
      count++;
      if (g.shared) shared++;
      dof += g.y.length - 1;
      pooled = Math.hypot(pooled,norm(centered(g.y)));
    }
    return {count,shared,dof,sd:dof ? pooled/Math.sqrt(dof) : null};
  }

  // Exponents of kg, m, s, A, K. This screen intentionally does not convert values.
  const dimensions = new Map(Object.entries({
    '1':[0,0,0,0,0], rad:[0,0,0,0,0], '%':[0,0,0,0,0],
    kg:[1,0,0,0,0], g:[1,0,0,0,0], m:[0,1,0,0,0],
    s:[0,0,1,0,0], min:[0,0,1,0,0], h:[0,0,1,0,0],
    A:[0,0,0,1,0], K:[0,0,0,0,1], '°C':[0,0,0,0,1],
    Hz:[0,0,-1,0,0], N:[1,1,-2,0,0], Pa:[1,-1,-2,0,0],
    bar:[1,-1,-2,0,0], J:[1,2,-2,0,0], W:[1,2,-3,0,0],
    V:[1,2,-3,-1,0], 'Ω':[1,2,-3,-2,0], L:[0,3,0,0,0]
  }));
  function unit(name) {
    const text = /\[([^\[\]]+)\]\s*$/u.exec(name)?.[1];
    if (!text) return null;
    const parts = text.trim().replaceAll('²','^2').replaceAll('³','^3').split(/([*/·])/);
    const total = [...dimensions.get('1')];
    for (let i=0; i<parts.length; i+=2) {
      const token = /^([^\s^]+)(?:\^(-?\d))?$/.exec(parts[i].trim());
      if (!token) return null;
      const symbol = token[1], power = (parts[i-1] === '/' ? -1 : 1) * Number(token[2] ?? 1);
      const base = dimensions.get(symbol) ?? (/^[pnµumcdkMG](g|m|s|A|K|Hz|N|Pa|J|W|V|Ω|L)$/.test(symbol)
        ? dimensions.get(symbol.slice(1)) : null);
      if (!base) return null;
      base.forEach((x,j) => total[j] += x*power);
    }
    return total;
  }

  function unitCheck(ctx) {
    if (ctx.selected.portable === false) return 'unverified';
    const names = ctx.names.map(unit), target = names.at(-1);
    const same = (a,b) => a.every((x,j) => Number.isFinite(x) && x === b[j]);
    const scalar = dimensions.get('1');
    let mismatch = false;
    function inspect(node) {
      if (node.op === 'var') return node.index < names.length - 1 ? names[node.index] : null;
      if (node.op === 'num') return scalar;
      const [x,y] = node.args ?? [];
      if (!x) return null;
      const a = inspect(x), b = y && inspect(y);
      if (!a || (y && !b)) return null;
      switch (node.op) {
        case '+': case '-':
          if (x.op === 'num' && x.value === 0) return b;
          if (y.op === 'num' && y.value === 0) return a;
          if (!same(a,b)) mismatch = true;
          return a;
        case '*': return a.map((v,j) => v + b[j]);
        case '/': return a.map((v,j) => v - b[j]);
        case '^':
          if (!same(b,scalar)) mismatch = true;
          return y.op === 'num' ? a.map(v => v*y.value) : same(a,scalar) ? scalar : null;
        case 'sqrt': return a.map(v => v/2);
        case 'abs': return a;
        case 'sign': return scalar;
        case 'sin': case 'cos': case 'tan': case 'exp': case 'tanh': case 'log': case 'atan':
          if (!same(a,scalar)) mismatch = true;
          return scalar;
        default: return null;
      }
    }
    if (!ctx.selected.tree || !target) return 'unknown';
    const result = inspect(ctx.selected.tree);
    if (!result) return 'unknown';
    return mismatch || !same(result,target) ? 'review' : 'compatible';
  }

  // Substitute t = sqrt(df) tan(theta) into the Student density. The central
  // probability becomes a ratio of integrals of cos(theta)^(df-1).
  function t95(df) {
    function area(theta) {
      const c = Math.cos(theta), s = Math.sin(theta);
      let value = df % 2 ? theta : s;
      for (let k=df%2 ? 2 : 3; k<df; k+=2) {
        value = (s*c**(k-1) + (k-1)*value) / k;
      }
      return value;
    }
    const target = .95 * area(Math.PI/2);
    let lo = 0, hi = Math.PI/2;
    for (let i=0; i<52; i++) {
      const mid = (lo+hi)/2;
      if (area(mid)<target) lo = mid;
      else hi = mid;
    }
    return Math.sqrt(df)*Math.tan((lo+hi)/2);
  }

  function degree(tree) {
    if (tree?.op === 'num') return 0;
    if (tree?.op === 'var' && tree.index === 0) return 1;
    if (!tree?.args) return Infinity;
    const [a,b] = tree.args.map(degree);
    if (tree.op === '+' || tree.op === '-') return Math.max(a,b);
    if (tree.op === '*') return a+b;
    if (tree.op === '/' && b === 0) return a;
    return Infinity;
  }

  // Verify a free, unweighted straight-line fit before applying linear-model
  // intervals. Never infer the number of fitted coefficients from display text.
  function lineIntervals(ctx) {
    const {selected,data} = ctx;
    if (selected.portable === false || degree(selected.tree) !== 1 || ctx.names.length !== 2) return null;
    const x = [], y = [], estimates = [];
    for (let i=0; i<data.length; i++) {
      if (selected.mask[i] !== '0') continue;
      x.push(data[i][0]);
      y.push(data[i][1]);
      estimates.push(selected.pred[i]);
    }
    const n = x.length;
    if (n<3) return null;
    const mx = mean(x), my = mean(y), sx = norm(centered(x));
    if (!(sx>0 && Number.isFinite(sx))) return null;
    const slope = x.reduce((sum,v,i) => sum + ((v-mx)/sx)*(y[i]-my),0)/sx;
    const intercept = my-slope*mx;
    const expected = v => my+slope*(v-mx);
    const scale = y.reduce((r,v) => Math.max(r,Math.abs(v)),0);
    if (!Number.isFinite(intercept) || estimates.some((p,i) =>
        !Number.isFinite(p) || Math.abs(p-expected(x[i])) > scale*1e-10)) return null;
    const residual = norm(x.map((v,i) => y[i]-expected(v))) / Math.sqrt(n-2);
    if (!Number.isFinite(residual) || residual <= 128*Number.EPSILON*scale) return null;
    const width = t95(n-2)*residual;
    const slopeRadius = width/sx, interceptRadius = width*Math.hypot(1/Math.sqrt(n),mx/sx);
    if (!Number.isFinite(slopeRadius) || !Number.isFinite(interceptRadius)) return null;
    return {
      slope, intercept, slopeRadius, interceptRadius, mx,
      predict(v) {
        const center = expected(v), radius = width*Math.hypot(1,1/Math.sqrt(n),(v-mx)/sx);
        return Number.isFinite(center) && Number.isFinite(radius) ? {center,radius} : null;
      }
    };
  }

  function report(ctx, intervals = lineIntervals(ctx)) {
    const t = translator(ctx), f = formatter(ctx), lines = [];
    const partitions = [
      ['2', t('Abschlusstest','Final test')],
      ['1', t('Modellwahl','Selection')],
      ['0', t('Anpassung','Fit')]
    ];
    const scores = partitions.map(([part]) => statistics(ctx,part));
    const [test,selection,fit] = scores;
    const final = test.n + test.missing > 0;
    const score = final ? test : selection;
    if (score.n || score.missing) {
      let note = final ? t('Nur vor der Modellwahl reservierte, bisher ungenutzte Daten prüfen die Verallgemeinerung unabhängig.',
        'Only previously unused data reserved before model selection provide an independent check.')
        : t('Die Auswahlwerte haben die Modellwahl beeinflusst. Für eine unabhängige Prüfung neue Daten verwenden.',
          'Selection rows informed the choice of model. Use fresh data for an independent test.');
      if (final && (ctx.reused || ctx.frozen && ctx.frozen !== ctx.selected)) {
        note = t('Das Testset wurde bereits geöffnet. Dieser Vergleich ist explorativ.',
          'The test set was already revealed. This comparison is exploratory.');
      }
      if (final && score.n) {
        const known = new Set([...(fit.inputs || []), ...(selection.inputs || [])].map(x => x.join(',')));
        const repeated = score.inputs.filter(x => known.has(x.join(','))).length;
        if (repeated) note += t(' Testzeilen mit bekannten Eingaben ', ' Test rows with known inputs ')+
          repeated+'/'+score.n+t('. Sie prüfen keine neuen Einstellungen.', '. These do not test new settings.');
      }
      if (score.n && fit.n && !score.missing && !fit.missing) {
        const diff = score.rmse-fit.rmse;
        note += ' ' + t('RMSE gegenüber Anpassung ', 'RMSE change from fit ')+(diff>0?'+':'')+f(diff)+'.';
      }
      lines.push([final ? t('Prüfung am Abschlusstest','Assessment on final test')
        : t('Vorläufige Prüfung an der Auswahl','Preliminary assessment on selection'),note]);
    }
    for (const [j,[,title]] of partitions.entries()) {
      const s = scores[j];
      if (!s.n && !s.missing) continue;
      const fields = [];
      if (s.missing) fields.push(t('Undefinierte Vorhersagen ', 'Undefined predictions ') +
        s.missing + t('. Werte nur für gültige Zeilen.', '. Metrics only for valid rows.'));
      if (s.n) {
        fields.push('n = '+s.n, 'RMSE '+f(s.rmse), 'MAE '+f(s.mae), 'Bias '+f(s.bias),
          'Max |Δ| '+f(s.max), 'R² '+f(s.r2));
        if (s.within !== undefined) fields.push(s.within+'/'+s.n +
          t(' innerhalb von ±',' within ±')+f(ctx.tolerance));
        if (s.inside !== undefined) fields.push(t('Mit Messunsicherheit ±','With measurement uncertainty ±')+
          f(ctx.uncertainty)+' · '+s.inside+t(' innerhalb, ',' inside, ')+s.outside+
          t(' außerhalb, ',' outside, ')+s.unclear+t(' unklar',' inconclusive'));
        if (s === score) {
          const hints = patterns(ctx,s);
          if (hints.length) fields.push(hints.join(' '));
        }
      }
      lines.push([title,fields.join(' · ')]);
    }
    if (intervals) {
      const a = intervals;
      lines.push([t('95-%-Konfidenzintervalle der Geraden','95% line confidence intervals'),
        t('Steigung ','Slope ')+f(a.slope)+' ± '+f(a.slopeRadius)+
        t(' · Achsenabschnitt ',' · Intercept ')+f(a.intercept)+' ± '+f(a.interceptRadius)+
        t('. Je Parameter unter Annahme eines vorab festgelegten linearen Modells mit unabhängigen normalverteilten Fehlern gleicher Varianz. Die Modellwahl kann die Abdeckung verringern.',
        '. Per parameter assuming a prespecified linear model with independent normal errors of equal variance. Model selection may reduce coverage.')]);
    }
    const rep = repeats(ctx);
    const description = rep.count ? [
      rep.count + t(' mehrfach gemessene Einstellungen. Gepoolte Standardabweichung ',
        ' replicated settings. Pooled standard deviation ') + f(rep.sd) + ' ('+rep.dof+' df).',
      rep.shared ? rep.shared + t(' in Anpassung und Auswahl. Neue Einstellungen separat testen.',
        ' in both fit and selection. Test new settings separately.') : ''
    ].join(' ').trim() : t('Gleiche Eingabewerte mehrfach messen, um die Streuung zu schätzen.',
      'Repeat observations at identical inputs to estimate scatter.');
    lines.push([t('Wiederholungen vor dem Abschlusstest','Replicates before the final test'),description]);
    const status = unitCheck(ctx);
    const info = status === 'unverified' ? t('Rückprüfung fehlgeschlagen. Keine Dimensionsprüfung.',
      'Expression check failed. Dimension check unavailable.') : status === 'unknown'
      ? t('Für die Prüfung bekannte Einheiten in eckigen Klammern angeben, z. B. Zeit [s] und Weg [m].',
          'Add known units in brackets for dimension checks, e.g. Time [s] and Distance [m].')
      : (status === 'compatible'
          ? t('Dimensionen passen zusammen.', 'Dimensions agree.')
          : t('Dimensionen weichen ab. Einheiten der Koeffizienten und Variablen prüfen.',
            'Dimensions differ. Check the units of coefficients and variables.')) +
        t(' Zahlen gelten als dimensionslos. Skalen und Nullpunkte bitte separat prüfen.',
          ' Numbers count as dimensionless. Check scales and offsets separately.');
    lines.push([t('Einheiten','Units'),info]);
    return lines;
  }

  function bounds(ctx) {
    const first = ctx.selected.mask.indexOf('0');
    if (first < 0) return [];
    const ranges = ctx.data[first].slice(0,-1).map(() => [Infinity,-Infinity]);
    for (let i=0; i<ctx.data.length; i++) {
      if (ctx.selected.mask[i] !== '0') continue;
      const row = ctx.data[i];
      ranges.forEach((limit,k) => {
        limit[0] = Math.min(limit[0], row[k]);
        limit[1] = Math.max(limit[1], row[k]);
      });
    }
    return ranges;
  }
  function* grid(ranges) {
    // Limit the number of predictions. For >2 variables, sweep one axis at
    // a time about the midpoint and add the main diagonal, never a full cube.
    const n = ranges.length;
    const steps = n === 1 ? 100 : 20;
    const axis = ([a,b],i) => i === 0 ? a : i === steps ? b :
      Math.max(a,Math.min(b,a*(1-i/steps)+b*(i/steps)));
    for (let i=0; i<=steps; i++) {
      if (n === 2) {
        for (let j=0; j<=steps; j++) yield [axis(ranges[0],i), axis(ranges[1],j)];
      } else {
        yield ranges.map(range => axis(range,i));
        if (n > 2) for (let j=0; j<n; j++) yield ranges.map((range,k) => axis(range,k===j ? i : steps/2));
      }
    }
  }

  function measurement(ctx, other, ranges = bounds(ctx)) {
    const fitBounds = bounds(ctx);
    if (!other?.tree || !ctx.selected.tree || !ctx.evaluate || other.mask !== ctx.selected.mask ||
        other.portable === false || ctx.selected.portable === false ||
        ranges.length !== fitBounds.length || !ranges.length ||
        ranges.some(([a,b]) => !Number.isFinite(a) || !Number.isFinite(b) || a>b)) return null;
    const pair = [ctx.selected,other];
    const selection = pair.map(selected => statistics({...ctx,selected},'1'));
    if (selection.some(s => s.missing || !s.n)) return null;
    const radii = selection.map(s => s.max + (validBound(ctx.uncertainty) ? ctx.uncertainty : 0));
    if (!Number.isFinite(radii[0]+radii[1])) return null;
    let best = null;
    for (const point of grid(ranges)) {
      const prediction = pair.map(m => ctx.evaluate(m.tree,point));
      const gap = Math.abs(prediction[0]-prediction[1]);
      if (!Number.isFinite(gap) || (best && gap<=best.gap)) continue;
      const floor = 64*Number.EPSILON*Math.max(...prediction.map(Math.abs));
      const separated = gap > radii[0]+radii[1]+floor;
      const beyond = point.some((x,k) => x<fitBounds[k][0] || x>fitBounds[k][1]);
      best = {point,prediction,radii,gap,separated,beyond};
    }
    return best;
  }

  function append(parent, tag, text = '') {
    const el = document.createElement(tag);
    el.textContent = text;
    parent.append(el);
    return el;
  }

  function planner(parent,ctx) {
    const t = translator(ctx), f = formatter(ctx);
    const alternatives = ctx.models.filter(m => m !== ctx.selected && m.tree && m.portable !== false && m.expr !== ctx.selected.expr);
    if (!ctx.selected.tree || ctx.selected.portable === false || !alternatives.length || !ctx.evaluate) {
      append(parent,'p',t('Für die Messplanung sind zwei auswertbare Formeln nötig.',
        'Measurement planning requires two executable formulas.'));
      return;
    }
    const label = m => t(m.name,m.nameEn || m.name);
    const name = m => ctx.models.some(o => o !== m && label(o) === label(m))
      ? label(m)+' (#'+(ctx.models.indexOf(m)+1)+')' : label(m);
    append(parent,'p',t('Aktuelles Modell · ', 'Selected model · ')+name(ctx.selected));
    const list = append(append(parent,'label',t('Vergleichsmodell','Compare with')),'select');
    alternatives.forEach((m,i) => list.add(new Option(name(m),String(i))));
    const fields = bounds(ctx).map(([lo,hi],i) => {
      const row = append(parent,'div');
      row.className = 'pair';
      return [lo,hi].map((value,k) => {
        const input = append(append(row,'label',ctx.names[i]+(k?' · Max':' · Min')),'input');
        input.type = 'number';
        input.step = 'any';
        input.value = String(value);
        return input;
      });
    });
    append(parent,'small',t(
      'Nur realisierbare Bereiche angeben. Das Raster startet mit den Grenzen der Anpassungsdaten. Bei mehr als zwei Eingaben werden nur Achsen durch den Mittelpunkt und die Hauptdiagonale geprüft.',
      'Use feasible ranges only. The grid starts at the fit data bounds. Above two inputs only axes through the midpoint and the main diagonal are checked.'));
    const button = append(parent,'button',t('Messpunkte vergleichen','Compare measurement points'));
    button.type = 'button';
    button.className = 'outline';
    const result = append(parent,'div');
    result.setAttribute('aria-live','polite');
    for (const input of [list,...fields.flat()]) input.oninput = () => result.replaceChildren();
    function refresh() {
      result.replaceChildren();
      const other = alternatives[Number(list.value)];
      const ranges = fields.map(pair => pair.map(input => input.valueAsNumber));
      if (ranges.some(([a,b]) => !Number.isFinite(a) || !Number.isFinite(b) || a>b)) {
        append(result,'p',t('Gültige Grenzen mit Min ≤ Max eingeben.', 'Enter finite limits with Min ≤ Max.'));
        return;
      }
      const m = measurement(ctx,other,ranges);
      if (!m) {
        append(result,'p',t('Kein gemeinsamer gültiger Messpunkt oder fehlende Auswahlfehler.',
          'No shared valid point or missing selection errors.'));
        return;
      }
      append(result,'strong',m.separated ? t('Messvorschlag','Suggested measurement') :
        t('Keine Trennung auf diesem Raster','No separation on this grid'));
      append(result,'p',t('Größter Abstand ', 'Largest difference ')+f(m.gap)+
        t(' bei ', ' at ')+m.point.map((v,i) => ctx.names[i]+' = '+String(v)).join(' · '));
      const names = [name(ctx.selected),name(other)];
      names.forEach((name,i) => append(result,'p',name+' · '+f(m.prediction[i])+' ± '+f(m.radii[i])));
      if (m.beyond) append(result,'strong',t('Außerhalb des Anpassungsbereichs.', 'Outside the fit range.'));
      if (!validBound(ctx.uncertainty)) append(result,'small',t(
        'Vorläufiger Vergleich ohne Messunsicherheit. Genauigkeit des Geräts eintragen.',
        'Provisional comparison without measurement uncertainty. Enter the instrument accuracy.'));
      append(result,'small',t(
        'Die Spannen addieren zum größten absoluten Auswahlfehler die angegebene Messunsicherheit. Das ist eine Schätzung ohne statistische Garantie. Polstellen und unzulässige Kombinationen ausschließen.',
        'Bands add the stated measurement uncertainty to the largest absolute selection error. This estimate carries no coverage guarantee. Exclude poles and infeasible combinations.'));
      const observation = append(append(result,'label',t('Neue Messung · ','New observation · ')+ctx.names.at(-1)),'input');
      observation.type = 'number';
      observation.step = 'any';
      const verdict = append(result,'p');
      observation.oninput = () => {
        const v = observation.valueAsNumber;
        const matching = names.filter((_,i) => Math.abs(m.prediction[i]-v) <= m.radii[i]);
        verdict.textContent = !Number.isFinite(v) ? '' : matching.length
          ? t('Innerhalb der Spanne von ', 'Within the band of ')+matching.join(' · ')
          : t('Außerhalb beider Spannen.', 'Outside both bands.');
      };
    }
    button.onclick = refresh;
    refresh();
  }

  function render(el,ctx) {
    el.replaceChildren();
    el.classList.add('lab-diagnostics');
    const t = translator(ctx);
    append(el,'small',t(
      'Residuum = Messwert − Vorhersage. Bias ist das mittlere Residuum. Muster sind Hinweise. Wer nach dem Abschlusstest das Modell ändert, braucht neue Testdaten.',
      'Residual = observation − prediction. Bias is the mean residual. Patterns are exploratory. Changes after the final test require new test data.'));
    const intervals = lineIntervals(ctx);
    for (const [title,value] of report(ctx,intervals)) {
      const block = append(el,'div');
      append(block,'strong',title);
      append(block,'p',value);
    }
    if (intervals) {
      const block = append(el,'details');
      append(block,'summary',t('95-%-Vorhersageintervall der Geraden','95% line prediction interval'));
      append(block,'small',t('Für eine einzelne neue Messung unter denselben Modellannahmen.',
        'For a single new observation under the same linear model assumptions.'));
      const input = append(append(block,'label',ctx.names[0]),'input');
      input.type = 'number';
      input.step = 'any';
      input.value = String(intervals.mx);
      const f = formatter(ctx);
      const output = append(block,'p'), [lo,hi] = bounds(ctx)[0];
      output.setAttribute('aria-live','polite');
      input.oninput = () => {
        const x = input.valueAsNumber, p = intervals.predict(x);
        output.textContent = p ? ctx.names[1]+' · '+f(p.center)+' ± '+f(p.radius)+
          (x<lo || x>hi ? t(' · Extrapolation prüfen',' · Check extrapolation') : '') : '–';
      };
      input.oninput();
    }
    const details = append(el,'details');
    append(details,'summary',t('Wo als Nächstes messen?', 'Where to measure next?'));
    details.ontoggle = () => {
      if (details.open && details.childElementCount === 1) planner(details,ctx);
    };
  }
  return Object.freeze({render,report,statistics,patterns,repeats,unitCheck,bounds,measurement,lineIntervals});
})();
if (typeof module !== 'undefined' && module.exports) module.exports = LabDiagnostics;
