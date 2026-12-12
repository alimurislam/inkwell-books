package com.inkwell.bookshop.service;

import com.inkwell.bookshop.dto.ProfileDetails;
import com.inkwell.bookshop.dto.ProfileForm;
import com.inkwell.bookshop.dto.RegistrationForm;
import com.inkwell.bookshop.dto.UserEditForm;
import com.inkwell.bookshop.model.AuthorProfile;
import com.inkwell.bookshop.model.CustomerProfile;
import com.inkwell.bookshop.model.PublisherProfile;
import com.inkwell.bookshop.model.Role;
import com.inkwell.bookshop.model.User;
import com.inkwell.bookshop.repository.AuthorProfileRepository;
import com.inkwell.bookshop.repository.BookRepository;
import com.inkwell.bookshop.repository.CustomerProfileRepository;
import com.inkwell.bookshop.repository.PublisherProfileRepository;
import com.inkwell.bookshop.repository.RoleRepository;
import com.inkwell.bookshop.repository.UserRepository;
import com.inkwell.bookshop.repository.PasswordResetRequestRepository;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.HashSet;
import java.util.Locale;
import java.util.Objects;
import java.util.Set;

/**
 * Creating, changing and deleting user accounts together with their role profile.
 * Each public write method is one transaction, so a user is never left with a role but
 * no profile, or with a new role while the old profile is still there.
 */
@Service
@Transactional(readOnly = true)
public class AccountService {

    /** Roles a visitor may choose when registering. ADMIN is deliberately excluded. */
    public static final Set<String> SELF_REGISTER_ROLES = Set.of("customer", "author", "publisher");
    /** Roles an admin may assign. */
    public static final Set<String> ALL_ROLES = Set.of("customer", "author", "publisher", "admin");

    private final UserRepository userRepository;
    private final RoleRepository roleRepository;
    private final AuthorProfileRepository authorRepo;
    private final PublisherProfileRepository publisherRepo;
    private final CustomerProfileRepository customerRepo;
    private final BookRepository bookRepository;
    private final PasswordEncoder passwordEncoder;
    private final PasswordResetRequestRepository resetRequests;

    public AccountService(UserRepository userRepository,
                          RoleRepository roleRepository,
                          AuthorProfileRepository authorRepo,
                          PublisherProfileRepository publisherRepo,
                          CustomerProfileRepository customerRepo,
                          BookRepository bookRepository,
                          PasswordEncoder passwordEncoder,
                          PasswordResetRequestRepository resetRequests) {
        this.resetRequests = resetRequests;
        this.userRepository = userRepository;
        this.roleRepository = roleRepository;
        this.authorRepo = authorRepo;
        this.publisherRepo = publisherRepo;
        this.customerRepo = customerRepo;
        this.bookRepository = bookRepository;
        this.passwordEncoder = passwordEncoder;
    }

    /** "  Author " -> "author"; null -> "". */
    public static String normalizeRole(String role) {
        return role == null ? "" : role.trim().toLowerCase(Locale.ROOT);
    }

    /** The user's single role without the ROLE_ prefix, e.g. "author"; "" if none. */
    public static String currentRole(User user) {
        if (user.getRoles() == null || user.getRoles().isEmpty()) {
            return "";
        }
        return normalizeRole(user.getRoles().iterator().next().getName().replace("ROLE_", ""));
    }

    /** Self-service sign-up: customer, author or publisher only. */
    @Transactional
    public User register(RegistrationForm form) {
        return createUser(form, SELF_REGISTER_ROLES);
    }

    /** Admin "add user": any role, including admin. */
    @Transactional
    public User createByAdmin(RegistrationForm form) {
        return createUser(form, ALL_ROLES);
    }

    private User createUser(RegistrationForm form, Set<String> allowedRoles) {
        String role = normalizeRole(form.getRoleType());
        if (!allowedRoles.contains(role)) {
            throw new BusinessException("Please choose a valid role.");
        }
        requireCompanyNameForPublisher(role, form.getCompanyName());
        if (userRepository.existsByUsername(form.getUsername())) {
            throw new BusinessException("Username \"" + form.getUsername() + "\" is already taken.");
        }
        User user = new User();
        user.setUsername(form.getUsername());
        user.setName(form.getName());
        user.setPassword(passwordEncoder.encode(form.getPassword()));
        Set<Role> roles = new HashSet<>();
        roles.add(findRole(role));
        user.setRoles(roles);

        User saved = userRepository.save(user);
        saveProfile(saved, role, form.profileDetails());
        return saved;
    }

    /** Pre-filled admin edit form for a user. */
    public UserEditForm editFormFor(Long id) {
        User user = userRepository.findById(id).orElseThrow(() -> new NotFoundException("User not found."));
        UserEditForm form = new UserEditForm();
        form.setId(user.getId());
        form.setUsername(user.getUsername());
        form.setName(user.getName());
        String role = currentRole(user);
        form.setRole(role);
        ProfileDetails details = profileDetails(id, role);
        form.setAddress(details.address());
        form.setPhone(details.phone());
        form.setCompanyName(details.companyName());
        return form;
    }

    /**
     * Admin edit of any user.
     *
     * @param actingAdminId the admin doing the edit; they can't rename themselves or change their own role,
     *                      since that would invalidate their own session or lock them out
     * @return true if the role was changed
     */
    @Transactional
    public boolean updateUser(UserEditForm form, Long actingAdminId) {
        User user = userRepository.findById(form.getId())
                .orElseThrow(() -> new NotFoundException("User not found."));
        String currentRole = currentRole(user);
        String role = normalizeRole(form.getRole());
        if (!ALL_ROLES.contains(role)) {
            throw new BusinessException("Please choose a valid role.");
        }
        requireCompanyNameForPublisher(role, form.getCompanyName());
        boolean renamed = !user.getUsername().equals(form.getUsername());
        boolean roleChanged = !role.equals(currentRole);
        if (Objects.equals(user.getId(), actingAdminId) && (renamed || roleChanged)) {
            throw new BusinessException("You can't change your own username or role. Ask another admin.");
        }
        if (renamed && userRepository.existsByUsername(form.getUsername())) {
            throw new BusinessException("Username \"" + form.getUsername() + "\" is already taken.");
        }

        user.setUsername(form.getUsername());
        user.setName(form.getName());
        if (form.getNewPassword() != null && !form.getNewPassword().isBlank()) {
            user.setPassword(passwordEncoder.encode(form.getNewPassword()));
            // A new password answers any forgotten-password request
            resetRequests.deleteByUserId(user.getId());
        }
        if (roleChanged) {
            ensureHasNoBooks(user, currentRole);
            deleteProfile(user.getId(), currentRole);
            user.getRoles().clear();
            user.getRoles().add(findRole(role));
        }
        userRepository.save(user);
        saveProfile(user, role, form.profileDetails());
        return roleChanged;
    }

    /** Pre-filled "my profile" form. */
    public ProfileForm profileFormFor(Long userId) {
        User user = userRepository.findById(userId).orElseThrow(() -> new NotFoundException("User not found."));
        ProfileDetails details = profileDetails(userId, currentRole(user));
        ProfileForm form = new ProfileForm();
        form.setName(user.getName());
        form.setAddress(details.address());
        form.setPhone(details.phone());
        form.setCompanyName(details.companyName());
        if ("author".equals(currentRole(user))) {
            authorRepo.findById(userId).ifPresent(p -> form.setBio(p.getBio()));
        }
        return form;
    }

    /** A logged-in user updating their own name, password and contact details. */
    @Transactional
    public void updateOwnProfile(Long userId, ProfileForm form) {
        User user = userRepository.findById(userId).orElseThrow(() -> new NotFoundException("User not found."));
        String role = currentRole(user);
        requireCompanyNameForPublisher(role, form.getCompanyName());
        user.setName(form.getName());
        if (form.getNewPassword() != null && !form.getNewPassword().isBlank()) {
            user.setPassword(passwordEncoder.encode(form.getNewPassword()));
            // The user changed it themselves, so any forgotten-password request is moot
            resetRequests.deleteByUserId(userId);
        }
        userRepository.save(user);
        saveProfile(user, role, form.profileDetails());
        if ("author".equals(role)) {
            authorRepo.findById(userId).ifPresent(p -> {
                String bio = form.getBio() == null ? null : form.getBio().strip();
                p.setBio(bio == null || bio.isEmpty() ? null : bio);
                authorRepo.save(p);
            });
        }
    }

    @Transactional
    public void deleteUser(Long id, Long actingAdminId) {
        User user = userRepository.findById(id)
                .orElseThrow(() -> new NotFoundException("User not found."));
        if (Objects.equals(user.getId(), actingAdminId)) {
            throw new BusinessException("You can't delete your own account.");
        }
        ensureHasNoBooks(user, currentRole(user));
        // Profiles, roles, carts and libraries are removed by ON DELETE CASCADE in the schema
        userRepository.delete(user);
    }

    private static void requireCompanyNameForPublisher(String role, String companyName) {
        if ("publisher".equals(role) && (companyName == null || companyName.isBlank())) {
            throw new BusinessException("Publishers need a company name.");
        }
    }

    private void ensureHasNoBooks(User user, String role) {
        long books = switch (role) {
            case "author" -> bookRepository.countByAuthorId(user.getId());
            case "publisher" -> bookRepository.countByPublisherId(user.getId());
            default -> 0;
        };
        if (books > 0) {
            throw new BusinessException(user.getUsername() + " still has " + books
                    + " book(s) as " + role + ". Delete or reassign those books first.");
        }
    }

    private Role findRole(String role) {
        return roleRepository.findById("ROLE_" + role.toUpperCase(Locale.ROOT))
                .orElseThrow(() -> new IllegalStateException("Role missing from database: " + role));
    }

    private ProfileDetails profileDetails(Long id, String role) {
        return switch (role) {
            case "author" -> authorRepo.findById(id)
                    .map(p -> new ProfileDetails(p.getAddress(), p.getPhone(), null))
                    .orElse(new ProfileDetails(null, null, null));
            case "publisher" -> publisherRepo.findById(id)
                    .map(p -> new ProfileDetails(p.getAddress(), p.getPhone(), p.getCompanyName()))
                    .orElse(new ProfileDetails(null, null, null));
            case "customer" -> customerRepo.findById(id)
                    .map(p -> new ProfileDetails(p.getAddress(), p.getPhone(), null))
                    .orElse(new ProfileDetails(null, null, null));
            default -> new ProfileDetails(null, null, null);
        };
    }

    /** Creates the role's profile, or updates it if it already exists. Admins have no profile. */
    private void saveProfile(User user, String role, ProfileDetails details) {
        switch (role) {
            case "author" -> {
                AuthorProfile profile = authorRepo.findById(user.getId()).orElseGet(AuthorProfile::new);
                profile.setUser(user);
                profile.setAddress(details.address());
                profile.setPhone(details.phone());
                authorRepo.save(profile);
            }
            case "publisher" -> {
                PublisherProfile profile = publisherRepo.findById(user.getId()).orElseGet(PublisherProfile::new);
                profile.setUser(user);
                profile.setAddress(details.address());
                profile.setPhone(details.phone());
                profile.setCompanyName(details.companyName());
                publisherRepo.save(profile);
            }
            case "customer" -> {
                CustomerProfile profile = customerRepo.findById(user.getId()).orElseGet(CustomerProfile::new);
                profile.setUser(user);
                profile.setAddress(details.address());
                profile.setPhone(details.phone());
                customerRepo.save(profile);
            }
            default -> {
                // admin has no profile
            }
        }
    }

    private void deleteProfile(Long id, String role) {
        switch (role) {
            case "author" -> authorRepo.findById(id).ifPresent(authorRepo::delete);
            case "publisher" -> publisherRepo.findById(id).ifPresent(publisherRepo::delete);
            case "customer" -> customerRepo.findById(id).ifPresent(customerRepo::delete);
            default -> {
                // admin has no profile
            }
        }
        // Make sure the old profile row is gone before the new one is inserted
        authorRepo.flush();
    }
}
