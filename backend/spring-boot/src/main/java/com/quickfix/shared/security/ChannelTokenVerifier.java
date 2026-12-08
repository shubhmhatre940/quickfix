package com.quickfix.shared.security;

import java.util.Optional;

public interface ChannelTokenVerifier {

    Optional<AuthenticatedPrincipal> verifyAccessToken(String token, AuthChannel expectedChannel);
}
