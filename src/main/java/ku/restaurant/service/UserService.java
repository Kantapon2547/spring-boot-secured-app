package ku.restaurant.service;

import jakarta.persistence.EntityExistsException;
import ku.restaurant.dto.SignupRequest;
import ku.restaurant.entity.User;
import ku.restaurant.repository.UserRepository;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;

import java.time.Instant;

@Service
public class UserService {

    private static final Logger logger =
            LoggerFactory.getLogger(UserService.class);

    private UserRepository userRepository;
    private PasswordEncoder encoder;

    @Autowired
    public UserService(
            UserRepository userRepository,
            PasswordEncoder encoder) {

        this.userRepository = userRepository;
        this.encoder = encoder;
    }

    public boolean userExists(String username) {
        return userRepository.existsByUsername(username);
    }

    // Register a normal username/password user
    public void createUser(SignupRequest request) {

        if (userExists(request.getUsername())) {
            throw new EntityExistsException(
                    "Error: Username is already taken!"
            );
        }

        User dao = new User();

        dao.setUsername(request.getUsername());
        dao.setPassword(encoder.encode(request.getPassword()));
        dao.setName(request.getName());
        dao.setRole("ROLE_USER");
        dao.setProvider("LOCAL");
        dao.setCreatedAt(Instant.now());

        userRepository.save(dao);

        logger.info(
                "New user registered: {} with role {}",
                dao.getUsername(),
                dao.getRole()
        );
    }

    // Find an existing Google user or create a new one
    public User findOrCreateGoogleUser(String email, String name) {

        User user = userRepository.findByUsername(email);

        if (user == null) {

            User dao = new User();

            dao.setUsername(email);
            dao.setName(name);
            dao.setPassword(encoder.encode("NO_PASSWORD"));
            dao.setRole("ROLE_USER");
            dao.setProvider("GOOGLE");
            dao.setCreatedAt(Instant.now());

            user = userRepository.save(dao);

            logger.info(
                    "New Google user registered: {} with role {}",
                    user.getUsername(),
                    user.getRole()
            );
        }

        return user;
    }
}
