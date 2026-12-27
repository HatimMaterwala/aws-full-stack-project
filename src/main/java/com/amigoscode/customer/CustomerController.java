package com.amigoscode.customer;

import com.amigoscode.jwt.JWTUtil;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.multipart.MultipartFile;

import java.util.List;

@RestController
@RequestMapping("api/v1/customers")
public class CustomerController {

    // The rule: you are an admin, OR the id in the URL is your own id.
    // "principal" is the logged-in customer. Spring checks this BEFORE the method runs,
    // and answers 403 if the rule says no.
    private static final String ADMIN_OR_OWNER =
            "hasRole('ADMIN') or #customerId == principal.id";

    private final CustomerService customerService;
    private final JWTUtil jwtUtil;

    public CustomerController(CustomerService customerService,
                              JWTUtil jwtUtil) {
        this.customerService = customerService;
        this.jwtUtil = jwtUtil;
    }

    // The full list has everyone's email, so only an admin can see it
    @PreAuthorize("hasRole('ADMIN')")
    @GetMapping
    public List<CustomerDTO> getCustomers() {
        return customerService.getAllCustomers();
    }

    // "Who am I?" Gives back the account of the person who is logged in.
    @GetMapping("me")
    public CustomerDTO getMe(@AuthenticationPrincipal Customer me) {
        return customerService.getCustomer(me.getId());
    }

    @PreAuthorize(ADMIN_OR_OWNER)
    @GetMapping("{customerId}")
    public CustomerDTO getCustomer(
            @PathVariable("customerId") Integer customerId) {
        return customerService.getCustomer(customerId);
    }

    @PostMapping
    public ResponseEntity<?> registerCustomer(
            @RequestBody CustomerRegistrationRequest request) {
        customerService.addCustomer(request);
        String jwtToken = jwtUtil.issueToken(request.email(), "ROLE_USER");
        return ResponseEntity.ok()
                .header(HttpHeaders.AUTHORIZATION, jwtToken)
                .build();
    }

    @PreAuthorize(ADMIN_OR_OWNER)
    @DeleteMapping("{customerId}")
    public void deleteCustomer(
            @PathVariable("customerId") Integer customerId) {
        customerService.deleteCustomerById(customerId);
    }

    @PreAuthorize(ADMIN_OR_OWNER)
    @PutMapping("{customerId}")
    public void updateCustomer(
            @PathVariable("customerId") Integer customerId,
            @RequestBody CustomerUpdateRequest updateRequest) {
        customerService.updateCustomer(customerId, updateRequest);
    }

    @PreAuthorize(ADMIN_OR_OWNER)
    @PostMapping(
            value = "/{customerId}/profile-image",
            consumes = MediaType.MULTIPART_FORM_DATA_VALUE
    )
    public void uploadProfileImage(
            @PathVariable("customerId") Integer customerId,
            @RequestParam("file") MultipartFile file
            ){
        customerService.uploadCustomerProfileImage(customerId,file);
    }

    // Returns a temporary link to the photo, as JSON.
    // You must be logged in, and it must be your own photo (or you are an admin).
    @PreAuthorize(ADMIN_OR_OWNER)
    @GetMapping("/{customerId}/profile-image")
    public ProfileImageLink getProfileImageLink(
            @PathVariable("customerId") Integer customerId) {
        return customerService.getCustomerProfileImageLink(customerId);
    }
}
