package tn.markethub.identity.internal.service;

import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import tn.markethub.identity.UserDirectory;
import tn.markethub.identity.UserInfo;
import tn.markethub.identity.internal.domain.AppUserEntity;
import tn.markethub.identity.internal.domain.AppUserRepository;
import tn.markethub.shared.ApiException;

import java.util.UUID;

@Service
public class UserDirectoryImpl implements UserDirectory {

    private final AppUserRepository userRepository;

    public UserDirectoryImpl(AppUserRepository userRepository) {
        this.userRepository = userRepository;
    }

    @Override
    @Transactional(readOnly = true)
    public UserInfo get(UUID userId) {
        AppUserEntity user = userRepository.findById(userId)
                .orElseThrow(() -> ApiException.notFound("User not found"));
        return new UserInfo(user.getId(), user.getEmail(), user.getFullName(), user.getStatus(), user.getRoles());
    }
}

