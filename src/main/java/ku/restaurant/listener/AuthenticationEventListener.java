package ku.restaurant.listener;

import ku.restaurant.service.UserService;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.context.event.EventListener;
import org.springframework.security.authentication.event.AuthenticationFailureBadCredentialsEvent;
import org.springframework.security.authentication.event.AuthenticationSuccessEvent;
import org.springframework.security.core.GrantedAuthority;
import org.springframework.security.core.userdetails.UserDetails;
import org.springframework.stereotype.Component;

import java.time.Instant;
import java.util.List;

@Component
public class AuthenticationEventListener {
    Logger logger = LoggerFactory.getLogger(AuthenticationEventListener.class);

    private UserService userService;

    @Autowired
    public AuthenticationEventListener(UserService userService) {
        this.userService = userService;
    }

    @EventListener
    public void onSuccess(AuthenticationSuccessEvent event) {
        UserDetails user = (UserDetails) event.getAuthentication().getPrincipal();
        List<String> roles = user.getAuthorities().stream()
                .map(GrantedAuthority::getAuthority)
                .toList();
        logger.info("{} has successfully logged in at {} with roles {}",
                user.getUsername(), Instant.now(), roles);
    }

    // Users only ever see a generic message; the log records the real cause.
    @EventListener
    public void onFailure(AuthenticationFailureBadCredentialsEvent event) {
        String username = String.valueOf(event.getAuthentication().getPrincipal());

        if (userService.userExists(username))
            logger.warn("Failed login attempt [incorrect PASSWORD]");
        else
            logger.warn("Failed login attempt [incorrect USERNAME]");
    }
}
