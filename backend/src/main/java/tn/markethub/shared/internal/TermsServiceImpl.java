package tn.markethub.shared.internal;

import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import tn.markethub.shared.ApiException;
import tn.markethub.shared.TermsService;

import java.util.List;

@Service
public class TermsServiceImpl implements TermsService {

    private final TermsVersionRepository repository;

    public TermsServiceImpl(TermsVersionRepository repository) {
        this.repository = repository;
    }

    @Override
    @Transactional(readOnly = true)
    public TermsInfo current(String kind) {
        return repository.findFirstByKindOrderByPublishedAtDesc(kind)
                .map(this::toInfo)
                .orElseThrow(() -> ApiException.notFound("No terms published for kind " + kind));
    }

    @Override
    @Transactional(readOnly = true)
    public List<TermsInfo> all() {
        return repository.findAllByOrderByPublishedAtDesc().stream().map(this::toInfo).toList();
    }

    private TermsInfo toInfo(TermsVersionEntity e) {
        return new TermsInfo(e.getId(), e.getKind(), e.getVersion(), e.getContent(), e.getPublishedAt());
    }
}

