package de.regelsuche.formellabor;

import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;

/** Exercise the packaged JAR without the compilation classpath or an external server. */
public final class LocalLabChecks {
    private LocalLabChecks() {}

    public static void main(String[] args) throws Exception {
        try (var lab = new LocalLab(); var client = HttpClient.newHttpClient()) {
            var url = lab.uri();
            var response = HttpResponse.BodyHandlers.ofString();
            var index = client.send(HttpRequest.newBuilder(url).GET().build(), response);
            if (index.statusCode() != 200 || !index.body().contains("connect-src 'self'")
                    || !index.body().contains("data-engine=\"jvm\"")) throw new AssertionError();
            var request = HttpRequest.newBuilder(url.resolve("search")).header("Content-Type", "application/json")
                    .POST(HttpRequest.BodyPublishers.ofString("""
                        {"profile":"STANDARD","cpuMillis":1500,"overrides":{},"positiveRealReciprocals":false,
                        "data":"0,1\\n1,3\\n2,5\\n3,7\\n4,9\\n5,11\\n6,13\\n7,15\\n8,17\\n9,19\\n10,21\\n11,23"}
                        """));
            if (client.send(request.build(), response).statusCode() != 403) throw new AssertionError();
            request.header("Origin", "http://" + url.getAuthority());
            var result = client.send(request.build(), response);
            if (result.statusCode() != 200 || !result.body().contains("\"formula\":\"")
                    || !result.body().contains("\"stages\"")) throw new AssertionError(result.body());
            for (String invalid : new String[] {"{}", "{\"a\":[[]]}", " ".repeat(512 * 1024 + 1)}) {
                int status = client.send(request.POST(HttpRequest.BodyPublishers.ofString(invalid)).build(), response).statusCode();
                if (status != (invalid.isBlank() ? 413 : 400)) throw new AssertionError(status);
            }
        }
        System.out.println("Verified local JVM search, request limits and origin checks in the packaged lab.");
    }
}
