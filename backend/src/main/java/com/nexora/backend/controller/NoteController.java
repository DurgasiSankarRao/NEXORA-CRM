
package com.nexora.backend.controller;

import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Pageable;
import org.springframework.data.domain.Sort;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.Authentication;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.server.ResponseStatusException;

import com.nexora.backend.entity.Customer;
import com.nexora.backend.entity.Note;
import com.nexora.backend.entity.User;
import com.nexora.backend.service.CustomerService;
import com.nexora.backend.service.NoteService;
import com.nexora.backend.service.UserService;

import jakarta.validation.Valid;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

@RestController
@RequestMapping("/api/customers/{customerId}/notes")
public class NoteController {

    private final NoteService noteService;
    private final UserService userService;
    private final CustomerService customerService;

    public NoteController(
            NoteService noteService,
            UserService userService,
            CustomerService customerService) {

        this.noteService = noteService;
        this.userService = userService;
        this.customerService = customerService;
    }

    public record NoteRequest(

            @NotBlank(message = "Note content is required")
            @Size(max = 5000, message = "Note content must not exceed 5000 characters")
            String content) {
    }

    @GetMapping
    public Page<NoteResponse> getCustomerNotes(
            @PathVariable Long customerId,
            @RequestParam(required = false) String search,
            @RequestParam(defaultValue = "0") int page,
            @RequestParam(defaultValue = "10") int size,
            Authentication authentication) {

        if (page < 0 || size < 1 || size > 100) {
            throw new IllegalArgumentException(
                    "Page must be non-negative and size must be between 1 and 100");
        }

        User currentUser = getCurrentUser(authentication);
        checkCustomerAccess(customerId, currentUser);

        Pageable pageable = PageRequest.of(
                page,
                size,
                Sort.by(Sort.Direction.DESC, "createdAt"));

        return noteService.getCustomerNotes(customerId, search, pageable)
                .map(NoteResponse::new);
    }

    @GetMapping("/{noteId}")
    public NoteResponse getNote(
            @PathVariable Long customerId,
            @PathVariable Long noteId,
            Authentication authentication) {

        User currentUser = getCurrentUser(authentication);
        checkCustomerAccess(customerId, currentUser);

        Note note = getNoteForCustomer(customerId, noteId);

        return new NoteResponse(note);
    }

    @PostMapping
    public ResponseEntity<NoteResponse> createNote(
            @PathVariable Long customerId,
            @Valid @RequestBody NoteRequest request,
            Authentication authentication) {

        User currentUser = getCurrentUser(authentication);
        checkCustomerAccess(customerId, currentUser);

        Note note = noteService.createNote(
                customerId,
                request.content(),
                authentication.getName());

        return ResponseEntity.status(HttpStatus.CREATED)
                .body(new NoteResponse(note));
    }

    @PutMapping("/{noteId}")
    public NoteResponse updateNote(
            @PathVariable Long customerId,
            @PathVariable Long noteId,
            @Valid @RequestBody NoteRequest request,
            Authentication authentication) {

        User currentUser = getCurrentUser(authentication);
        checkCustomerAccess(customerId, currentUser);

        getNoteForCustomer(customerId, noteId);

        Note note = noteService.updateNote(
                noteId,
                request.content(),
                authentication.getName());

        return new NoteResponse(note);
    }

    @DeleteMapping("/{noteId}")
    public ResponseEntity<Void> deleteNote(
            @PathVariable Long customerId,
            @PathVariable Long noteId,
            Authentication authentication) {

        User currentUser = getCurrentUser(authentication);
        checkCustomerAccess(customerId, currentUser);

        getNoteForCustomer(customerId, noteId);

        noteService.deleteNote(noteId);

        return ResponseEntity.noContent().build();
    }

    private User getCurrentUser(Authentication authentication) {

        return userService.getUserByEmail(authentication.getName())
                .orElseThrow(() -> new ResponseStatusException(
                        HttpStatus.UNAUTHORIZED,
                        "Authenticated user not found"));
    }

    private boolean isSalesExecutive(User user) {

        return user.getRole().getName().name()
                .equals("SALES_EXECUTIVE");
    }

    private void checkCustomerAccess(Long customerId, User currentUser) {

        Customer customer = customerService.getCustomerById(customerId)
                .orElseThrow(() -> new ResponseStatusException(
                        HttpStatus.NOT_FOUND,
                        "Customer not found"));

        if (isSalesExecutive(currentUser)
                && (customer.getAssignedTo() == null
                || !customer.getAssignedTo().getId().equals(currentUser.getId()))) {

            throw new ResponseStatusException(
                    HttpStatus.NOT_FOUND,
                    "Customer not found");
        }
    }

    private Note getNoteForCustomer(Long customerId, Long noteId) {

        Note note = noteService.getNoteById(noteId);

        if (note.getCustomer() == null
                || !note.getCustomer().getId().equals(customerId)) {

            throw new com.nexora.backend.exception.ResourceNotFoundException(
                    "Note not found for this customer");
        }

        return note;
    }
}
