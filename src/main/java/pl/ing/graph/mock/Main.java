package pl.ing.graph.mock;

import com.github.tomakehurst.wiremock.WireMockServer;
import com.github.tomakehurst.wiremock.core.WireMockConfiguration;
import pl.ing.graph.mock.storage.GraphMockStorage;
import pl.ing.graph.mock.wiremock.GraphMockTransformer;

public class Main {
    public static void main(String[] args) {
        String mode = "ci";
        int port = 8080;
        boolean respondJson = false;
        for (String arg : args) {
            if (arg.startsWith("--mode=")) {
                mode = arg.substring("--mode=".length()).toLowerCase();
            } else if (arg.startsWith("--port=")) {
                port = Integer.parseInt(arg.substring("--port=".length()));
            } else if (arg.equals("--respondJson")) {
                respondJson = true;
            }
        }

        boolean mutable = "dev".equals(mode);
        GraphMockStorage storage = new GraphMockStorage(mutable);

        WireMockServer wireMockServer = new WireMockServer(WireMockConfiguration.wireMockConfig()
                .port(port)
                .extensions(new GraphMockTransformer(storage, respondJson)));
        wireMockServer.start();

        System.out.println("Graph Mock server started on port " + port + " in mode=" + mode + " (mutable=" + mutable + ", respondJson=" + respondJson + ")");
        Runtime.getRuntime().addShutdownHook(new Thread(wireMockServer::stop));
    }
}