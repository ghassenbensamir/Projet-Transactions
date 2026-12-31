package tn.markethub.contract.internal.pki;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;
import tn.markethub.shared.ApiException;

import java.io.InputStream;
import java.nio.file.Files;
import java.nio.file.Path;
import java.security.KeyStore;
import java.security.PrivateKey;
import java.security.cert.Certificate;
import java.security.cert.X509Certificate;
import java.util.ArrayList;
import java.util.Collections;
import java.util.Enumeration;
import java.util.List;

/**
 * Loads the platform signing keystore and the simulated TSA keystore (PKCS12, created by OpenSSL
 * or, for local development, by {@link PkiGenerator}).
 */
@Service
public class PkiService {

    private final Path signingPath;
    private final String signingPassword;
    private final Path tsaPath;
    private final String tsaPassword;
    private final boolean bootstrap;
    private volatile SigningMaterial material;

    public PkiService(@Value("${app.pki.signing-keystore:./infra/pki/signing.p12}") String signingPath,
                      @Value("${app.pki.signing-password:}") String signingPassword,
                      @Value("${app.pki.tsa-keystore:./infra/pki/tsa.p12}") String tsaPath,
                      @Value("${app.pki.tsa-password:}") String tsaPassword,
                      @Value("${app.pki.bootstrap:false}") boolean bootstrap) {
        this.signingPath = Path.of(signingPath);
        this.signingPassword = signingPassword;
        this.tsaPath = Path.of(tsaPath);
        this.tsaPassword = tsaPassword;
        this.bootstrap = bootstrap;
    }

    public SigningMaterial material() {
        SigningMaterial current = material;
        if (current != null) {
            return current;
        }
        synchronized (this) {
            if (material == null) {
                material = loadOrBootstrap();
            }
            return material;
        }
    }

    private SigningMaterial loadOrBootstrap() {
        try {
            if (signingPassword == null || signingPassword.isBlank()
                    || tsaPassword == null || tsaPassword.isBlank()) {
                throw ApiException.serviceUnavailable(
                        "PKI passwords are not configured (PKI_SIGNING_PASSWORD / PKI_TSA_PASSWORD)");
            }
            if (!Files.exists(signingPath) || !Files.exists(tsaPath)) {
                if (!bootstrap) {
                    throw ApiException.serviceUnavailable(
                            "PKI keystores not found. Run infra/pki/generate-pki.sh or set PKI_BOOTSTRAP=true for development");
                }
                PkiGenerator.generate(signingPath, signingPassword, tsaPath, tsaPassword);
            }
            Loaded signing = load(signingPath, signingPassword);
            Loaded tsa = load(tsaPath, tsaPassword);
            return new SigningMaterial(
                    signing.key(), signing.leaf(), signing.chain(),
                    tsa.key(), tsa.leaf(), tsa.chain());
        } catch (ApiException ex) {
            throw ex;
        } catch (Exception ex) {
            throw new ApiException(org.springframework.http.HttpStatus.SERVICE_UNAVAILABLE,
                    "Unable to load PKI keystores: " + ex.getMessage(), ex);
        }
    }

    private Loaded load(Path path, String password) throws Exception {
        KeyStore keyStore = KeyStore.getInstance("PKCS12");
        try (InputStream in = Files.newInputStream(path)) {
            keyStore.load(in, password.toCharArray());
        }
        Enumeration<String> aliases = keyStore.aliases();
        String keyAlias = null;
        while (aliases.hasMoreElements()) {
            String alias = aliases.nextElement();
            if (keyStore.isKeyEntry(alias)) {
                keyAlias = alias;
                break;
            }
        }
        if (keyAlias == null) {
            throw new IllegalStateException("No private key entry in " + path);
        }
        PrivateKey key = (PrivateKey) keyStore.getKey(keyAlias, password.toCharArray());
        Certificate[] chain = keyStore.getCertificateChain(keyAlias);
        if (chain == null || chain.length == 0) {
            Certificate certificate = keyStore.getCertificate(keyAlias);
            if (certificate == null) {
                throw new IllegalStateException("No certificate for key in " + path);
            }
            chain = new Certificate[]{certificate};
        }
        List<X509Certificate> certificates = new ArrayList<>();
        for (Certificate certificate : chain) {
            certificates.add((X509Certificate) certificate);
        }
        return new Loaded(key, certificates.get(0), Collections.unmodifiableList(certificates));
    }

    private record Loaded(PrivateKey key, X509Certificate leaf, List<X509Certificate> chain) {
    }
}

