package tn.markethub.contract.internal.pki;

import java.security.PrivateKey;
import java.security.cert.X509Certificate;
import java.util.List;

public record SigningMaterial(
        PrivateKey signingKey,
        X509Certificate signingCert,
        List<X509Certificate> signingChain,
        PrivateKey tsaKey,
        X509Certificate tsaCert,
        List<X509Certificate> tsaChain
) {
}

