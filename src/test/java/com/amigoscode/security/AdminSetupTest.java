package com.amigoscode.security;

import com.amigoscode.customer.Customer;
import com.amigoscode.customer.CustomerRepository;
import com.amigoscode.customer.Gender;
import com.amigoscode.customer.Role;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.util.Optional;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class AdminSetupTest {

    @Mock
    private CustomerRepository customerRepository;

    @Test
    void makesTheAccountAnAdmin() {
        Customer customer = new Customer(
                1, "Alex", "alex@example.com", "password", 21, Gender.MALE);
        when(customerRepository.findCustomerByEmail("alex@example.com"))
                .thenReturn(Optional.of(customer));

        new AdminSetup(customerRepository, "alex@example.com").run();

        assertThat(customer.getRole()).isEqualTo(Role.ADMIN);
        verify(customerRepository).save(customer);
    }

    @Test
    void doesNothingWhenTheSettingIsEmpty() {
        new AdminSetup(customerRepository, "").run();

        verifyNoInteractions(customerRepository);
    }

    @Test
    void doesNotCreateAnAccount() {
        when(customerRepository.findCustomerByEmail("nobody@example.com"))
                .thenReturn(Optional.empty());

        new AdminSetup(customerRepository, "nobody@example.com").run();

        verify(customerRepository, never()).save(any());
    }
}
