package tn.markethub.contract.internal.service;

import com.lowagie.text.Document;
import com.lowagie.text.Font;
import com.lowagie.text.PageSize;
import com.lowagie.text.Paragraph;
import com.lowagie.text.pdf.PdfWriter;

import java.io.ByteArrayOutputStream;
import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.format.DateTimeFormatter;

/**
 * Generates the human readable rental contract PDF that will then be hashed and signed.
 */
public final class ContractPdfGenerator {

    private static final DateTimeFormatter DATE_FORMAT = DateTimeFormatter.ofPattern("dd/MM/yyyy");

    private ContractPdfGenerator() {
    }

    public static byte[] generate(ContractPdfData data) {
        try (ByteArrayOutputStream out = new ByteArrayOutputStream()) {
            Document document = new Document(PageSize.A4, 50, 50, 50, 50);
            PdfWriter.getInstance(document, out);
            document.open();
            Font titleFont = new Font(Font.HELVETICA, 16, Font.BOLD);
            Font bold = new Font(Font.HELVETICA, 11, Font.BOLD);
            Font normal = new Font(Font.HELVETICA, 11);

            document.add(new Paragraph("CONTRAT DE LOCATION", titleFont));
            document.add(new Paragraph("Numéro : " + data.contractNumber(), normal));
            document.add(new Paragraph("Signature électronique par MarketHub", normal));
            document.add(new Paragraph(" ", normal));

            document.add(new Paragraph("Parties", bold));
            document.add(new Paragraph("Loueur : " + data.lenderName() + " (" + data.lenderEmail() + ")", normal));
            document.add(new Paragraph("Locataire : " + data.renterName() + " (" + data.renterEmail() + ")", normal));
            document.add(new Paragraph(" ", normal));

            document.add(new Paragraph("Objet", bold));
            document.add(new Paragraph("Objet loué : " + data.itemTitle(), normal));
            document.add(new Paragraph("Période : du " + format(data.startDate())
                    + " au " + format(data.endDate()) + " (jours inclus)", normal));
            document.add(new Paragraph(" ", normal));

            document.add(new Paragraph("Conditions financières", bold));
            document.add(new Paragraph("Loyer : " + money(data.rentCents()), normal));
            document.add(new Paragraph("Frais de service locataire : " + money(data.platformFeeCents()), normal));
            document.add(new Paragraph("Commission plateforme (prélevée sur le loyer) : "
                    + money(data.commissionCents()), normal));
            document.add(new Paragraph("Caution (pré-autorisation) : " + money(data.depositCents()), normal));
            document.add(new Paragraph(" ", normal));

            document.add(new Paragraph("Clauses", bold));
            document.add(new Paragraph(
                    "Le locataire s'engage à utiliser l'objet avec diligence et à le restituer dans l'état "
                            + "constaté à la remise. En cas de dommage constaté au retour, la plateforme peut "
                            + "capturer tout ou partie de la caution après validation par l'administration.",
                    normal));
            document.add(new Paragraph(
                    "Le loueur s'engage à remettre l'objet conforme à la description. La caution est une "
                            + "pré-autorisation bancaire : elle est libérée si aucun litige n'est retenu.",
                    normal));
            document.add(new Paragraph(
                    "Le présent contrat est scellé cryptographiquement : son empreinte SHA-256 est signée "
                            + "par la clé de la plateforme et horodatée par l'autorité d'horodatage de test. "
                            + "Toute modification d'un octet du PDF invalide la signature.",
                    normal));
            document.add(new Paragraph(" ", normal));
            document.add(new Paragraph("Fait par voie électronique le " + data.signedAt(), normal));
            document.close();
            return out.toByteArray();
        } catch (Exception ex) {
            throw new IllegalStateException("Unable to generate contract PDF", ex);
        }
    }

    private static String format(LocalDate date) {
        return date == null ? "-" : DATE_FORMAT.format(date);
    }

    private static String money(long cents) {
        return BigDecimal.valueOf(cents, 2).toPlainString() + " EUR";
    }

    public record ContractPdfData(
            String contractNumber,
            String renterName,
            String renterEmail,
            String lenderName,
            String lenderEmail,
            String itemTitle,
            LocalDate startDate,
            LocalDate endDate,
            long rentCents,
            long depositCents,
            long platformFeeCents,
            long commissionCents,
            String signedAt
    ) {
    }
}
