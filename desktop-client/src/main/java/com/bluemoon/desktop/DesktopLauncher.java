package com.bluemoon.desktop;

import java.io.InputStream;
import java.net.URI;
import java.nio.file.Files;
import java.nio.file.Path;
import java.security.KeyStore;
import java.util.Collections;
import javax.swing.JOptionPane;

/** Entry point for non-modular JavaFX Windows packaging. The Maven dev launcher is unchanged. */
public final class DesktopLauncher {
    private DesktopLauncher() {}

    public static void main(String[] args) {
        try {
            String configured = System.getProperty("bluemoon.api",
                    System.getenv().getOrDefault("BLUEMOON_API", "https://localhost:8443"));
            URI api = URI.create(configured);
            if (!"https".equalsIgnoreCase(api.getScheme()) || api.getHost() == null
                    || api.getUserInfo() != null || api.getFragment() != null || api.getQuery() != null) {
                throw new IllegalArgumentException("The packaged client requires a valid HTTPS backend URL.");
            }
            Path jar = Path.of(DesktopLauncher.class.getProtectionDomain().getCodeSource().getLocation().toURI());
            Path trustStore = jar.getParent().resolve("desktop-truststore.p12");
            KeyStore store = KeyStore.getInstance("PKCS12");
            try (InputStream in = Files.newInputStream(trustStore)) {
                store.load(in, "changeit".toCharArray());
            }
            var aliases = Collections.list(store.aliases());
            if (aliases.isEmpty()) throw new IllegalStateException("Empty public truststore.");
            for (String alias : aliases) {
                if (!store.isCertificateEntry(alias)) throw new IllegalStateException("Expected public certificates only.");
            }
            System.setProperty("bluemoon.api", configured);
            System.setProperty("javax.net.ssl.trustStore", trustStore.toAbsolutePath().toString());
            System.setProperty("javax.net.ssl.trustStoreType", "PKCS12");
            System.setProperty("javax.net.ssl.trustStorePassword", "changeit");
            App.main(args);
        } catch (Exception e) {
            JOptionPane.showMessageDialog(null, "BlueMoon could not start. Check the HTTPS address and public CA truststore.",
                    "BlueMoon", JOptionPane.ERROR_MESSAGE);
            System.err.println("BlueMoon launcher failed: " + e.getClass().getSimpleName());
            System.exit(1);
        }
    }
}
