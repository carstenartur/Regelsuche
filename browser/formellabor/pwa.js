// Downloaded HTML and JVM sessions stay independent of the public app.
(() => {
  'use strict';
  const page = '/Regelsuche/demos/Regelsuche-Formellabor.html';
  const hosted = location.origin === 'https://carstenartur.github.io';
  const local = ['127.0.0.1','localhost','[::1]'].includes(location.hostname);
  if (!(hosted || local) || !window.isSecureContext || location.pathname !== page ||
      location.search || document.documentElement.dataset.engine !== 'offline') return;

  const area = document.getElementById('lab-offline');
  let promptEvent = null, status = 'pending', installed = false;
  function paint() {
    if (!area) return;
    const en = document.documentElement.lang === 'en';
    area.replaceChildren();
    area.hidden = status === 'pending';
    if (area.hidden) return;
    const line = document.createElement('small');
    area.append(line);
    if (status === 'failed') {
      line.textContent = en ? 'Offline installation unavailable. Save the original HTML for offline use.'
        : 'Offline-Installation nicht verfügbar. Für die Offline-Nutzung die ursprüngliche HTML-Datei sichern.';
      return;
    }
    line.textContent = en ? 'Ready offline. Save your data separately as a project.'
      : 'Offline bereit. Messdaten separat als Projekt sichern.';
    if (installed || window.matchMedia('(display-mode: standalone)').matches || navigator.standalone) return;
    if (!promptEvent) {
      line.append(en ? ' Install from the browser menu or add to the Home Screen.'
        : ' Über das Browsermenü installieren oder zum Home-Bildschirm hinzufügen.');
      return;
    }
    const button = document.createElement('button');
    button.type = 'button';
    button.className = 'textbtn';
    button.textContent = en ? 'Install Formellabor' : 'Formellabor installieren';
    button.onclick = async () => {
      const prompt = promptEvent;
      promptEvent = null;
      button.disabled = true;
      try {
        await prompt.prompt();
        installed = (await prompt.userChoice).outcome === 'accepted';
      } catch {
        // The browser may have already used the single-use install prompt.
      }
      paint();
    };
    area.append(button);
  }

  if (area) {
    window.addEventListener('beforeinstallprompt', event => {
      if (status === 'failed') return;
      event.preventDefault();
      promptEvent = event;
      paint();
    });
    window.addEventListener('appinstalled', () => { installed = true; paint(); });
    new MutationObserver(paint).observe(document.documentElement,{attributes:true,attributeFilter:['lang']});
  }
  for (const [rel,href] of [
    ['manifest','formellabor-app.webmanifest'],
    ['icon','formellabor-icon.svg'],
    ['apple-touch-icon','formellabor-icon-180.png']
  ]) {
    const link = document.createElement('link');
    link.rel = rel;
    link.href = href;
    document.head.append(link);
  }
  function failed() {
    status = 'failed';
    paint();
  }
  if (!('serviceWorker' in navigator)) return failed();
  navigator.serviceWorker.register('./formellabor-sw.js', {scope:page,updateViaCache:'none'})
    .then(registration => {
      const worker = registration.installing;
      if (!registration.active && worker) worker.addEventListener('statechange', () => {
        if (worker.state === 'redundant' && !registration.active) failed();
      });
      return navigator.serviceWorker.ready;
    })
    .then(() => { status = 'ready'; paint(); })
    .catch(failed);
})();
