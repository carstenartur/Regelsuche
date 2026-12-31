package de.regelsuche.e2e;

import static org.junit.jupiter.api.Assertions.assertEquals;

import com.microsoft.playwright.Browser;
import com.microsoft.playwright.Page;
import com.microsoft.playwright.Playwright;
import java.nio.file.Path;
import java.util.List;
import org.junit.jupiter.api.Test;

/** Exercise the actual offline modules in the same pinned Chromium as the Workbench. */
class FormellaborBrowserTest {
    @Test
    void fitOnTrainingRowsAndExportTheChosenCurve() {
        Path lab = Path.of(System.getProperty("regelsuche.repositoryRoot"), "browser", "formellabor");
        try (Playwright playwright = Playwright.create();
                Browser browser = playwright.chromium().launch()) {
            Page page = browser.newPage();
            for (String file : List.of("formula.js", "discovery.js", "models.js", "diagnostics.js",
                    "calibration.js", "firmware.js", "calibration-report.js")) {
                page.addScriptTag(new Page.AddScriptTagOptions().setPath(lab.resolve(file)));
            }
            assertEquals(Boolean.TRUE, page.evaluate("""
                () => {
                    const data = Array.from({length:61}, (_,i) => [i,20+60*Math.exp(-i/30)]);
                    const mask = LabModels.partition(data,12,false);
                    const fit = data.filter((_,i) => mask[i]==='0');
                    const entries = LabDiscovery.search(fit.map(r => [r[0]]),fit.map(r => r[1]));
                    const [selected] = LabModels.rank(data,mask,entries);
                    const ctx = {data,selected,revealTest:false};
                    const hidden = LabDiagnostics.statistics(ctx,'2');
                    ctx.revealTest = true;
                    const final = LabDiagnostics.statistics(ctx,'2');
                    const formatted = key => LabFormula.format(selected.tree,key);
                    const copy = LabFormula.fromJSON(formatted('json'));
                    const formats = Object.keys(LabFormula.formats);
                    return fit.length===40 && hidden.n===0 && final.n===12 && final.rmse<1e-10
                        && formats.length===18 && formats.every(key => formatted(key).length>0)
                        && Math.abs(LabFormula.evaluate(copy,[120])-(20+60*Math.exp(-4)))<1e-10;
                }
                """));
            assertEquals(Boolean.TRUE, page.evaluate("""
                () => {
                    const options = {monotone:'up', absolute:0.1};
                    const fit = [[0,1],[1,3],[3,7]], check = [[2,5]];
                    const run = LabCalibration.train(fit,check,options);
                    const m = run.models[run.selected];
                    const report = CalibrationReport.html({
                        lang:'en', names:['<em>reading</em>','reference'], fit, selection:check,
                        options, job:run, model:m, firmware:{target:'esp32',mode:'fixed'},
                        reserved:1, revealed:false, get test(){throw Error('Concealed test accessed')}
                    });
                    return report.includes('Calibration report') && report.includes('&lt;em&gt;reading')
                        && !report.includes('<em>reading') && report.includes('Final test concealed')
                        && m.selection.violations===0 && run.next.length>0
                        && Number.isNaN(LabCalibration.evaluate(m,4))
                        && LabCalibration.train(fit,check,{...options,maxY:0,allowed:['affine']}).selected===-1
                        && ['float','fixed'].every(mode => {
                            const spec = {...options,mode,target:'stm32'};
                            const result = LabFirmware.analyze(m,check,spec);
                            const code = LabFirmware.generate(m,spec);
                            return result.violations===0 && result.probeFailures===0
                                && code.header.includes('calibration_eval') && code.tests.includes('main(');
                        });
                }
                """));
        }
    }
}
