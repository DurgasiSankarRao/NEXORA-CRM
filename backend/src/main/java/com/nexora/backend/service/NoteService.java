package com.nexora.backend.service;

import java.time.LocalDateTime;
import java.util.Objects;

import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.dao.OptimisticLockingFailureException;
import org.springframework.http.HttpStatus;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.server.ResponseStatusException;

import com.nexora.backend.entity.Customer;
import com.nexora.backend.entity.Note;
import com.nexora.backend.entity.RoleType;
import com.nexora.backend.entity.User;
import com.nexora.backend.exception.ResourceNotFoundException;
import com.nexora.backend.repository.CustomerRepository;
import com.nexora.backend.repository.NoteRepository;
import com.nexora.backend.repository.UserRepository;

@Service
@Transactional
public class NoteService {

    private final NoteRepository noteRepository;
    private final CustomerRepository customerRepository;
    private final UserRepository userRepository;

    public NoteService(
            NoteRepository noteRepository,
            CustomerRepository customerRepository,
            UserRepository userRepository) {

        this.noteRepository = noteRepository;
        this.customerRepository = customerRepository;
        this.userRepository = userRepository;
    }

    @Transactional(readOnly = true)
    public Page<Note> getCustomerNotes(
            Long customerId,
            String search,
            Pageable pageable) {

        User currentUser = getAuthenticatedUser();

        Customer customer = getCustomer(customerId);

        checkCustomerAccess(customer, currentUser);

        if (search != null && !search.isBlank()) {

            return noteRepository
                    .findByCustomerIdAndDeletedFalseAndContentContainingIgnoreCase(
                            customerId,
                            search.strip(),
                            pageable);
        }

        return noteRepository
                .findByCustomerIdAndDeletedFalse(
                        customerId,
                        pageable);
    }

    @Transactional(readOnly = true)
    public Note getNoteById(
            Long customerId,
            Long noteId) {

        User currentUser = getAuthenticatedUser();

        return getAccessibleNote(
                customerId,
                noteId,
                currentUser);
    }

    public Note createNote(
            Long customerId,
            String content) {

        User currentUser = getAuthenticatedUser();

        Customer customer = getCustomer(customerId);

        checkCustomerAccess(customer, currentUser);

        String normalizedContent = validateContent(content);

        LocalDateTime now = LocalDateTime.now();

        Note note = new Note();

        note.setCustomer(customer);
        note.setContent(normalizedContent);
        note.setCreatedBy(currentUser);
        note.setCreatedAt(now);
        note.setUpdatedAt(now);
        note.setDeleted(false);

        return noteRepository.saveAndFlush(note);
    }

    public Note updateNote(
            Long customerId,
            Long noteId,
            String content,
            Long version) {

        User currentUser = getAuthenticatedUser();

        Note note = getAccessibleNote(
                customerId,
                noteId,
                currentUser);

        validateVersion(note, version);

        String normalizedContent = validateContent(content);

        note.setContent(normalizedContent);
        note.setUpdatedBy(currentUser);
        note.setUpdatedAt(LocalDateTime.now());

        return saveNoteWithVersionCheck(note);
    }

    public void deleteNote(
            Long customerId,
            Long noteId,
            Long version) {

        User currentUser = getAuthenticatedUser();

        Note note = getAccessibleNote(
                customerId,
                noteId,
                currentUser);

        validateVersion(note, version);

        note.setDeleted(true);
        note.setUpdatedBy(currentUser);
        note.setUpdatedAt(LocalDateTime.now());

        saveNoteWithVersionCheck(note);
    }

    private Note getAccessibleNote(
            Long customerId,
            Long noteId,
            User currentUser) {

        Customer customer = getCustomer(customerId);

        checkCustomerAccess(customer, currentUser);

        Note note = noteRepository
                .findByIdAndDeletedFalse(noteId)
                .orElseThrow(() ->
                        new ResourceNotFoundException(
                                "Note not found"));

        if (note.getCustomer() == null
                || !Objects.equals(
                        note.getCustomer().getId(),
                        customerId)) {

            throw new ResourceNotFoundException(
                    "Note not found for this customer");
        }

        return note;
    }

    private Note saveNoteWithVersionCheck(Note note) {

        try {

            return noteRepository.saveAndFlush(note);

        } catch (OptimisticLockingFailureException ex) {

            throw new ResponseStatusException(
                    HttpStatus.CONFLICT,
                    "Note has been modified by another request. Refresh and try again.",
                    ex);
        }
    }

    private void validateVersion(
            Note note,
            Long version) {

        if (version == null || version < 0) {

            throw new IllegalArgumentException(
                    "A valid note version is required");
        }

        if (!Objects.equals(note.getVersion(), version)) {

            throw new ResponseStatusException(
                    HttpStatus.CONFLICT,
                    "Note has been modified. Refresh and try again.");
        }
    }

    private Customer getCustomer(Long customerId) {

        return customerRepository.findById(customerId)
                .orElseThrow(() ->
                        new ResourceNotFoundException(
                                "Customer not found"));
    }

    private String validateContent(String content) {

        if (content == null || content.isBlank()) {

            throw new IllegalArgumentException(
                    "Note content is required");
        }

        if (content.length() > 5000) {

            throw new IllegalArgumentException(
                    "Note content must not exceed 5000 characters");
        }

        return content.strip();
    }

    private User getAuthenticatedUser() {

        Authentication authentication =
                SecurityContextHolder.getContext()
                        .getAuthentication();

        if (authentication == null
                || !authentication.isAuthenticated()
                || authentication.getName() == null) {

            throw new AccessDeniedException(
                    "Authentication is required");
        }

        User currentUser = userRepository
                .findByEmail(authentication.getName())
                .orElseThrow(() ->
                        new ResourceNotFoundException(
                                "Authenticated user not found"));

        if (!Boolean.TRUE.equals(currentUser.getActive())) {

            throw new AccessDeniedException(
                    "User account is inactive");
        }

        if (!isAdmin(currentUser)
                && !isSalesManager(currentUser)
                && !isSalesExecutive(currentUser)) {

            throw new AccessDeniedException(
                    "Unsupported user role");
        }

        return currentUser;
    }

    private void checkCustomerAccess(
            Customer customer,
            User currentUser) {

        if (customer == null) {

            throw new AccessDeniedException(
                    "You cannot access notes for this customer");
        }

        if (isAdmin(currentUser)) {

            return;
        }

        User assignedTo = customer.getAssignedTo();

        if (isSalesManager(currentUser)) {

            if (assignedTo == null
                    || Objects.equals(
                            assignedTo.getId(),
                            currentUser.getId())
                    || isDirectReport(
                            assignedTo,
                            currentUser)) {

                return;
            }

            throw new AccessDeniedException(
                    "You cannot access notes outside your team");
        }

        if (isSalesExecutive(currentUser)) {

            if (assignedTo != null
                    && Objects.equals(
                            assignedTo.getId(),
                            currentUser.getId())) {

                return;
            }

            throw new AccessDeniedException(
                    "You cannot access notes for this customer");
        }

        throw new AccessDeniedException(
                "You cannot access notes for this customer");
    }

    private boolean isDirectReport(
            User targetUser,
            User manager) {

        return targetUser != null
                && isSalesExecutive(targetUser)
                && targetUser.getManager() != null
                && Objects.equals(
                        targetUser.getManager().getId(),
                        manager.getId());
    }

    private boolean isAdmin(User user) {

        return user.getRole() != null
                && user.getRole().getName()
                        == RoleType.ADMIN;
    }

    private boolean isSalesManager(User user) {

        return user.getRole() != null
                && user.getRole().getName()
                        == RoleType.SALES_MANAGER;
    }

    private boolean isSalesExecutive(User user) {

        return user.getRole() != null
                && user.getRole().getName()
                        == RoleType.SALES_EXECUTIVE;
    }

}