package tn.markethub.shared;

import java.time.Instant;
import java.util.List;
import java.util.UUID;

/**
 * Public access to the versioned terms of use / terms of sale.
 */
public interface TermsService {

    TermsInfo current(String kind);

    List<TermsInfo> all();

    record TermsInfo(UUID id, String kind, String version, String content, Instant publishedAt) {
    }
}

