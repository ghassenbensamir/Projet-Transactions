package tn.markethub.contract.internal.pki;

import org.bouncycastle.asn1.x500.X500Name;
import org.bouncycastle.asn1.x509.BasicConstraints;
import org.bouncycastle.asn1.x509.Extension;
import org.bouncycastle.asn1.x509.KeyUsage;
import org.bouncycastle.asn1.x509.SubjectPublicKeyInfo;
import org.bouncycastle.cert.X509v3CertificateBuilder;
import org.bouncycastle.cert.jcajce.JcaX509CertificateConverter;
import org.bouncycastle.jce.provider.BouncyCastleProvider;
import org.bouncycastle.operator.ContentSigner;
import org.bouncycastle.operator.jcajce.JcaContentSignerBuilder;

import java.io.OutputStream;
import java.math.BigInteger;
import java.nio.file.Files;
import java.nio.file.Path;
import java.security.KeyPair;
import java.security.KeyPairGenerator;
import java.security.KeyStore;
import java.security.PrivateKey;
import java.security.SecureRandom;
import java.security.Security;
import java.security.cert.Certificate;
import java.security.cert.X509Certificate;
import java.time.Instant;
import java.time.temporal.ChronoUnit;
import java.util.Date;

/**
 * Development/test fallback that generates the same PKCS12 material as infra/pki/generate-pki.sh.
 * Only used when app.pki.bootstrap=true and the keystores are missing.
 */
public final class PkiGenerator {

    private PkiGenerator() {
    }

    public static void generate(Path signingPath, String signingPassword,
                                Path tsaPath, String tsaPassword) {
        try {
            if (Security.getProvider("BC") == null) {
                Security.addProvider(new BouncyCastleProvider());
            }
            KeyPair caPair = rsa();
            Instant now = Instant.now();
            Date notBefore = Date.from(now.minus(1, ChronoUnit.DAYS));
            Date notAfter = Date.from(now.plus(3650, ChronoUnit.DAYS));
            X500Name caName = new X500Name("CN=MarketHub Test CA, O=MarketHub");
            X509Certificate caCert = selfSigned(caName, caPair, notBefore, notAfter, true);

            KeyPair signingPair = rsa();
            X509Certificate signingCert = issued(
                    caName, caCert, caPair.getPrivate(), new X500Name("CN=MarketHub Signing, O=MarketHub"),
                    signingPair.getPublic(), notBefore, notAfter);

            KeyPair tsaPair = rsa();
            X509Certificate tsaCert = issued(
                    caName, caCert, caPair.getPrivate(), new X500Name("CN=MarketHub TSA, O=MarketHub"),
                    tsaPair.getPublic(), notBefore, notAfter);

            writePkcs12(signingPath, signingPassword, signingPair.getPrivate(), signingCert, caCert);
            writePkcs12(tsaPath, tsaPassword, tsaPair.getPrivate(), tsaCert, caCert);
        } catch (Exception ex) {
            throw new IllegalStateException("Unable to generate development PKI", ex);
        }
    }

    private static KeyPair rsa() throws Exception {
        KeyPairGenerator generator = KeyPairGenerator.getInstance("RSA");
        generator.initialize(2048, new SecureRandom());
        return generator.generateKeyPair();
    }

    private static X509Certificate selfSigned(X500Name name, KeyPair pair, Date notBefore, Date notAfter,
                                              boolean isCa) throws Exception {
        X509v3CertificateBuilder builder = new X509v3CertificateBuilder(
                name, BigInteger.valueOf(Math.abs(new SecureRandom().nextLong()) + 1),
                notBefore, notAfter, name, SubjectPublicKeyInfo.getInstance(pair.getPublic().getEncoded()));
        builder.addExtension(Extension.basicConstraints, true, new BasicConstraints(isCa));
        if (isCa) {
            builder.addExtension(Extension.keyUsage, true,
                    new KeyUsage(KeyUsage.keyCertSign | KeyUsage.cRLSign));
        }
        ContentSigner signer = new JcaContentSignerBuilder("SHA256withRSA")
                .setProvider("BC").build(pair.getPrivate());
        return new JcaX509CertificateConverter().setProvider("BC").getCertificate(builder.build(signer));
    }

    private static X509Certificate issued(X500Name issuerName, X509Certificate issuerCert, PrivateKey issuerKey,
                                          X500Name subject, java.security.PublicKey subjectKey,
                                          Date notBefore, Date notAfter) throws Exception {
        X509v3CertificateBuilder builder = new X509v3CertificateBuilder(
                issuerName, BigInteger.valueOf(Math.abs(new SecureRandom().nextLong()) + 1),
                notBefore, notAfter, subject, SubjectPublicKeyInfo.getInstance(subjectKey.getEncoded()));
        builder.addExtension(Extension.basicConstraints, true, new BasicConstraints(false));
        builder.addExtension(Extension.keyUsage, true,
                new KeyUsage(KeyUsage.digitalSignature | KeyUsage.nonRepudiation));
        ContentSigner signer = new JcaContentSignerBuilder("SHA256withRSA")
                .setProvider("BC").build(issuerKey);
        return new JcaX509CertificateConverter().setProvider("BC").getCertificate(builder.build(signer));
    }

    private static void writePkcs12(Path path, String password, PrivateKey key, X509Certificate leaf,
                                    X509Certificate ca) throws Exception {
        if (path.getParent() != null) {
            Files.createDirectories(path.getParent());
        }
        KeyStore keyStore = KeyStore.getInstance("PKCS12");
        keyStore.load(null, null);
        keyStore.setKeyEntry("key", key, password.toCharArray(), new Certificate[]{leaf, ca});
        try (OutputStream out = Files.newOutputStream(path)) {
            keyStore.store(out, password.toCharArray());
        }
    }
}

