package tn.markethub.shared.internal;

import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import tn.markethub.shared.PlatformSettings;
import tn.markethub.shared.ApiException;

import java.math.BigDecimal;
import java.util.LinkedHashMap;
import java.util.Map;

@Service
public class PlatformSettingsImpl implements PlatformSettings {

    private final PlatformSettingRepository repository;

    public PlatformSettingsImpl(PlatformSettingRepository repository) {
        this.repository = repository;
    }

    @Override
    @Transactional(readOnly = true)
    public BigDecimal getDecimal(String key, BigDecimal fallback) {
        String raw = get(key, null);
        if (raw == null || raw.isBlank()) {
            return fallback;
        }
        try {
            return new BigDecimal(raw);
        } catch (NumberFormatException ex) {
            return fallback;
        }
    }

    @Override
    @Transactional(readOnly = true)
    public int getInt(String key, int fallback) {
        String raw = get(key, null);
        if (raw == null || raw.isBlank()) {
            return fallback;
        }
        try {
            return Integer.parseInt(raw.trim());
        } catch (NumberFormatException ex) {
            return fallback;
        }
    }

    @Override
    @Transactional(readOnly = true)
    public String get(String key, String fallback) {
        return repository.findById(key).map(PlatformSettingEntity::getValue).orElse(fallback);
    }

    @Override
    @Transactional
    public void set(String key, String value) {
        if (key == null || key.isBlank() || value == null) {
            throw ApiException.badRequest("Invalid setting");
        }
        PlatformSettingEntity entity = repository.findById(key)
                .orElseGet(() -> new PlatformSettingEntity(key, value));
        entity.setValue(value);
        repository.save(entity);
    }

    @Override
    @Transactional(readOnly = true)
    public Map<String, String> all() {
        Map<String, String> result = new LinkedHashMap<>();
        repository.findAll().forEach(e -> result.put(e.getKey(), e.getValue()));
        return result;
    }
}

