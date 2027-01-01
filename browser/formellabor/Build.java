import java.io.File;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Comparator;
import java.util.List;
import java.util.Locale;
import java.util.regex.Pattern;
import java.util.stream.Collectors;

/** JDK 25 launcher. Maven resolves the tools, javac follows the actual checkout's source dependencies. */
final class Build {
    private static final String PACKAGE = "de.regelsuche.formellabor.";
    private static final String BRIDGE = PACKAGE + "BrowserFit";
    private static final Path OUTPUT = Path.of("target");
    private static final Path HTML = OUTPUT.resolve("Regelsuche-Formellabor.html");
    private static final Path JS = OUTPUT.resolve("BrowserFit.js");

    public static void main(String[] args) throws Exception {
        Files.createDirectories(OUTPUT);
        Files.deleteIfExists(HTML);
        Files.deleteIfExists(JS);
        Files.deleteIfExists(OUTPUT.resolve("jvm-reference.json"));
        Files.deleteIfExists(OUTPUT.resolve("catalog.json"));
        if (Runtime.version().feature() != 25 || args.length != 2) {
            throw new IllegalArgumentException("Expected JDK 25, the Maven runtime classpath and TeaVM version");
        }
        // Never allow old reactor output or project dependencies to mask a changed source.
        String jars = Arrays.stream(args[0].split(Pattern.quote(File.pathSeparator)))
                .filter(name -> name.endsWith(".jar"))
                .filter(name -> !Path.of(name).getFileName().toString().startsWith("regelsuche-"))
                .collect(Collectors.joining(File.pathSeparator));
        if (jars.isEmpty()) {
            throw new IllegalArgumentException("Expected only the compiler and library dependencies");
        }
        Path classes = Files.createTempDirectory(OUTPUT, "compile-");
        try {
            compile(classes, jars);
            String cp = classes + File.pathSeparator + jars;
            run("java", "-Xmx192m", "-cp", cp, PACKAGE + "BrowserFitChecks");
            run("java", "-Xmx640m", "-XX:ActiveProcessorCount=2", "-cp", cp,
                    "org.teavm.cli.TeaVMRunner", "-t", "js", "-d", OUTPUT.toString(),
                    "-f", JS.getFileName().toString(), "--js-module-type", "none", "-m", "-O", "1", BRIDGE);
            assemble(args[1]);
            packageLauncher(classes, jars);
        } finally {
            deleteTemporaryClasses(classes);
        }
        System.out.println("Offline HTML: " + HTML);
    }

    private static void deleteTemporaryClasses(Path classes) throws IOException {
        try (var paths = Files.walk(classes)) {
            for (Path path : paths.sorted(Comparator.reverseOrder()).toList()) Files.delete(path);
        }
    }

    private static void compile(Path classes, String jars) throws Exception {
        String sources = String.join(File.pathSeparator, "../../regelsuche-core/src/main/java",
                "../../regelsuche-math-algorithms/src/main/java", "../../regelsuche-discovery-sdk/src/main/java");
        run("javac", "-J-Xmx220m", "-J-XX:ActiveProcessorCount=2", "-proc:none", "-encoding", "UTF-8", "-Xlint:all,-serial,-try", "-Werror",
                "-cp", jars, "-sourcepath", sources, "-d", classes.toString(),
                "src/main/java/de/regelsuche/formellabor/BrowserFit.java",
                "src/test/java/de/regelsuche/formellabor/BrowserFitChecks.java");
    }

    private static void packageLauncher(Path tmp, String jars) throws Exception {
        Path classes = Files.createDirectory(tmp.resolve("launcher"));
        Path jar = OUTPUT.resolve("Regelsuche-Formellabor.jar");
        String sources = String.join(File.pathSeparator, "../../regelsuche-core/src/main/java",
                "../../regelsuche-math-algorithms/src/main/java", "../../regelsuche-discovery-sdk/src/main/java");
        run("javac", "-J-Xmx384m", "-J-XX:ActiveProcessorCount=2", "-proc:none", "-encoding", "UTF-8",
                "-Xlint:all,-serial,-try", "-Werror", "-cp", jars, "-sourcepath", sources, "-d", classes.toString(),
                "src/main/java/de/regelsuche/formellabor/LocalLab.java");
        run("jar", "--create", "--file", jar.toString(), "--main-class", PACKAGE + "LocalLab",
                "-C", classes.toString(), ".", "-C", OUTPUT.toString(), HTML.getFileName().toString(),
                "-C", "../..", "LICENSE");
        Path checks = Files.createDirectory(tmp.resolve("checks"));
        run("javac", "-proc:none", "-encoding", "UTF-8", "-Xlint:all", "-Werror", "-cp", jar.toString(),
                "-d", checks.toString(), "src/test/java/de/regelsuche/formellabor/LocalLabChecks.java");
        run("java", "-Xmx256m", "-cp", jar + File.pathSeparator + checks, PACKAGE + "LocalLabChecks");
    }

    private static void run(String executable, String... args) throws Exception {
        var command = new ArrayList<String>();
        command.add(Path.of(System.getProperty("java.home"), "bin", executable).toString());
        command.addAll(List.of(args));
        int code = new ProcessBuilder(command).inheritIO().start().waitFor();
        if (code != 0) throw new IOException(executable + " failed with exit code " + code);
    }

    private static void assemble(String version) throws IOException {
        String worker = Files.readString(JS);
        if (!worker.contains("compareMeasurements") || !worker.contains("estimate") || worker.toLowerCase(Locale.ROOT).contains("</script")) {
            throw new IOException("Unexpected TeaVM export or unsafe script boundary");
        }
        var notice = new StringBuilder(Files.readString(Path.of("../../LICENSE")));
        for (String file : List.of("TeaVM-NOTICE.txt", "TeaVM-LICENSE.txt", "TeaVM-attributions.txt",
                "JZlib.txt", "Joda-Time-NOTICE.txt")) {
            notice.append("\n").append(Files.readString(Path.of("notices", file)));
        }
        String licenses = notice.toString().replace("&", "&amp;").replace("<", "&lt;").replace(">", "&gt;");
        String examples = Files.readString(Path.of("examples.json")).replace("<", "\\u003c");
        String catalog = Files.readString(OUTPUT.resolve("catalog.json")).replace("<", "\\u003c");
        String discovery = Files.readString(Path.of("discovery.js"));
        if (discovery.toLowerCase(Locale.ROOT).contains("</script")) throw new IOException("Unexpected script end");
        String script = Files.readString(Path.of("formula.js")) + "\n" + Files.readString(Path.of("models.js"))
                + "\n" + Files.readString(Path.of("diagnostics.js")) + "\n" + Files.readString(Path.of("xlsx.js"))
                + "\n" + Files.readString(Path.of("data.js")) + "\n" + Files.readString(Path.of("compare.js"))
                + "\n" + Files.readString(Path.of("catalog.js")) + "\n" + Files.readString(Path.of("workbench.js"))
                + "\n" + Files.readString(Path.of("locale.js")) + "\n" + Files.readString(Path.of("gallery.js"))
                + "\n" + Files.readString(Path.of("projects.js")) + "\n" + Files.readString(Path.of("calibration.js"))
                + "\n" + Files.readString(Path.of("firmware.js")) + "\n" + Files.readString(Path.of("calibration-report.js"))
                + "\n" + Files.readString(Path.of("calibration-ui.js")) + "\n" + Files.readString(Path.of("events.js"))
                + "\n" + Files.readString(Path.of("pwa.js"))
                + "\n" + Files.readString(Path.of("solar/ui.js"))
                        .replace("__SOLAR__", Files.readString(Path.of("solar/samples.json")));
        if (script.toLowerCase(Locale.ROOT).contains("</script")) throw new IOException("Unexpected script end");
        String page = Files.readString(Path.of("index.template.html")).replace("__TEAVM__", version)
                .replace("__DISCOVERY__", discovery).replace("__STYLE__", Files.readString(Path.of("style.css"))).replace("__SCRIPT__", script)
                .replace("__CATALOG__", catalog).replace("__EXAMPLES__", examples).replace("__LICENSES__", licenses).replace("__CORE__", worker);
        if (!page.contains(discovery) || !page.contains(catalog) || !page.contains(script) || !page.contains(examples) || !page.contains(worker) || !page.contains(licenses) || !page.contains("self.onmessage")) {
            throw new IOException("Incomplete offline lab template");
        }
        Files.writeString(HTML, page);
    }
}
