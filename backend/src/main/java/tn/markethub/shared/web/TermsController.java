package tn.markethub.shared.web;

import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;
import tn.markethub.shared.TermsService;

import java.util.List;

@RestController
@RequestMapping("/api/terms")
public class TermsController {

    private final TermsService termsService;

    public TermsController(TermsService termsService) {
        this.termsService = termsService;
    }

    @GetMapping
    public List<TermsService.TermsInfo> all() {
        return termsService.all();
    }

    @GetMapping("/current")
    public TermsService.TermsInfo current(@RequestParam(defaultValue = "CGV") String kind) {
        return termsService.current(kind);
    }
}
