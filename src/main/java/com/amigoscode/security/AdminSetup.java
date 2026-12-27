package com.amigoscode.security;

import com.amigoscode.customer.CustomerRepository;
import com.amigoscode.customer.Role;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.CommandLineRunner;
import org.springframework.stereotype.Component;

/**
 * Makes the first admin.
 *
 * Someone has to be the first admin, but the app must not let people choose that themselves.
 * So we put the email in the ADMIN_EMAIL setting on the server. When the app starts,
 * the account with that email becomes ADMIN.
 *
 * Sign up FIRST, then set ADMIN_EMAIL. We don't check that people own the email they
 * sign up with, so if the account does not exist yet, a stranger could take that email.
 */
@Component
public class AdminSetup implements CommandLineRunner {

    private static final Logger log = LoggerFactory.getLogger(AdminSetup.class);

    private final CustomerRepository customerRepository;
    private final String adminEmail;

    // ":" with nothing after it means: use empty text if the setting is missing
    public AdminSetup(CustomerRepository customerRepository,
                      @Value("${app.admin-email:}") String adminEmail) {
        this.customerRepository = customerRepository;
        this.adminEmail = adminEmail.trim();
    }

    @Override
    public void run(String... args) {
        if (adminEmail.isEmpty()) {
            return;
        }

        customerRepository.findCustomerByEmail(adminEmail).ifPresentOrElse(
                customer -> {
                    customer.setRole(Role.ADMIN);
                    customerRepository.save(customer);
                    log.info("Customer {} is an admin", customer.getId());
                },
                () -> log.warn("ADMIN_EMAIL is set, but no account has that email")
        );
    }
}
