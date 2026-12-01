package com.reddit.user.auth;

import java.time.Instant;
import java.util.UUID;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.security.authentication.AuthenticationManager;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.userdetails.UserDetails;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import com.reddit.user.event.EventPublisher;
import com.reddit.user.event.Topics;
import com.reddit.user.event.UserRegisteredEvent;
import com.reddit.user.exception.SpringRedditException;
import com.reddit.user.jwt.JwtService;
import com.reddit.user.jwt.JwtServiceImpl;
import com.reddit.user.jwt.UserDetailsImpl;
import com.reddit.user.refreshToken.RefreshToken;
import com.reddit.user.refreshToken.RefreshTokenRequest;
import com.reddit.user.refreshToken.RefreshTokenService;
import com.reddit.user.user.Role;
import com.reddit.user.user.User;
import com.reddit.user.user.UserRepository;

import lombok.RequiredArgsConstructor;

@Service
@RequiredArgsConstructor
public class AuthService {

    private final PasswordEncoder passwordEncoder;
    private final UserRepository userRepository;
    private final VerificationTokenRepository verificationTokenRepository;
    private final AuthenticationManager authenticationManager;
    private final JwtService jwtService;
    private final JwtServiceImpl jwtServiceImpl;
    private final RefreshTokenService refreshTokenService;
    private final EventPublisher eventPublisher;

    @Value("${app.public-url}")
    private String publicUrl;

    @Transactional
    public void signup(RegisterRequest registerRequest) {
        User user = new User();
        user.setUsername(registerRequest.getUsername());
        user.setEmail(registerRequest.getEmail());
        user.setPassword(passwordEncoder.encode(registerRequest.getPassword()));
        user.setCreated(Instant.now());
        user.setEnabled(false);
        user.setRole(Role.USER);
        userRepository.save(user);

        String token = generateVerificationToken(user);

        // The activation mail is sent by notification-service, which reacts to this event.
        eventPublisher.publish(Topics.USER_REGISTERED, String.valueOf(user.getUserId()),
                new UserRegisteredEvent(UUID.randomUUID(), user.getUserId(), user.getUsername(), user.getEmail(),
                        publicUrl + "/api/v1/auth/accountVerification/" + token, Instant.now()));
    }

    @Transactional
    public LoginResponse login(LoginRequest loginRequest) {
        authenticationManager.authenticate(
                new UsernamePasswordAuthenticationToken(loginRequest.getUsername(), loginRequest.getPassword()));

        User user = userRepository.findByUsername(loginRequest.getUsername())
                .orElseThrow(() -> new SpringRedditException("User not found by username: " + loginRequest.getUsername()));

        if (!user.isEnabled()) {
            throw new SpringRedditException("User not enabled");
        }

        UserDetails userDetails = UserDetailsImpl.builder().user(user).build();
        String jwtToken = jwtService.generateToken(userDetails);

        return LoginResponse.builder()
                .username(user.getUsername())
                .token(jwtToken)
                .refreshToken(refreshTokenService.generateRefreshToken(user).getToken())
                .expiresAt(Instant.now().plusMillis(jwtServiceImpl.getjwtExpirationDate()))
                .build();
    }

    @Transactional
    public void verifyAccount(String token) {
        VerificationToken verificationToken = verificationTokenRepository.findByToken(token)
                .orElseThrow(() -> new SpringRedditException("Invalid token"));
        User user = userRepository.findByUsername(verificationToken.getUser().getUsername())
                .orElseThrow(() -> new SpringRedditException("User not found"));
        user.setEnabled(true);
    }

    @Transactional(readOnly = true)
    public LoginResponse refreshToken(RefreshTokenRequest refreshTokenRequest) {
        RefreshToken refreshToken = refreshTokenService.validateRefreshToken(refreshTokenRequest.getRefreshToken());

        User user = refreshToken.getUser();
        if (!user.isEnabled()) {
            throw new SpringRedditException("User not enabled");
        }
        if (!user.getUsername().equals(refreshTokenRequest.getUsername())) {
            throw new SpringRedditException(
                    "Refresh token does not belong to this user: " + refreshTokenRequest.getUsername());
        }

        UserDetails userDetails = UserDetailsImpl.builder().user(user).build();
        String jwtToken = jwtService.generateToken(userDetails);

        return LoginResponse.builder()
                .username(user.getUsername())
                .token(jwtToken)
                .refreshToken(refreshTokenRequest.getRefreshToken())
                .expiresAt(Instant.now().plusMillis(jwtServiceImpl.getjwtExpirationDate()))
                .build();
    }

    private String generateVerificationToken(User user) {
        String token = UUID.randomUUID().toString();
        VerificationToken verificationToken = new VerificationToken();
        verificationToken.setToken(token);
        verificationToken.setUser(user);
        verificationTokenRepository.save(verificationToken);
        return token;
    }
}
