
package com.nexora.backend.service;

import java.time.LocalDateTime;

import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import com.nexora.backend.entity.Customer;
import com.nexora.backend.entity.Note;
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

        if (!customerRepository.existsById(customerId)) {
            throw new ResourceNotFoundException("Customer not found");
        }

        if (search != null && !search.isBlank()) {
            return noteRepository
                    .findByCustomerIdAndDeletedFalseAndContentContainingIgnoreCase(
                            customerId, search.trim(), pageable);
        }

        return noteRepository
                .findByCustomerIdAndDeletedFalse(customerId, pageable);
    }

    @Transactional(readOnly = true)
    public Note getNoteById(Long noteId) {

        return noteRepository.findByIdAndDeletedFalse(noteId)
                .orElseThrow(() ->
                        new ResourceNotFoundException("Note not found"));
    }

    public Note createNote(
            Long customerId,
            String content,
            String email) {

        if (content == null || content.isBlank()) {
            throw new IllegalArgumentException(
                    "Note content is required");
        }

        if (content.length() > 5000) {
            throw new IllegalArgumentException(
                    "Note content must not exceed 5000 characters");
        }

        Customer customer = customerRepository.findById(customerId)
                .orElseThrow(() ->
                        new ResourceNotFoundException("Customer not found"));

        User user = getAuthenticatedUser(email);

        LocalDateTime now = LocalDateTime.now();

        Note note = new Note();
        note.setCustomer(customer);
        note.setContent(content.trim());
        note.setCreatedBy(user);
        note.setCreatedAt(now);
        note.setUpdatedAt(now);

        return noteRepository.save(note);
    }

    public Note updateNote(
            Long noteId,
            String content,
            String email) {

        if (content == null || content.isBlank()) {
            throw new IllegalArgumentException(
                    "Note content is required");
        }

        if (content.length() > 5000) {
            throw new IllegalArgumentException(
                    "Note content must not exceed 5000 characters");
        }

        Note note = getNoteById(noteId);
        User user = getAuthenticatedUser(email);

        note.setContent(content.trim());
        note.setUpdatedBy(user);
        note.setUpdatedAt(LocalDateTime.now());

        return noteRepository.save(note);
    }

    public void deleteNote(Long noteId) {

        Note note = getNoteById(noteId);
        note.setDeleted(true);
        noteRepository.save(note);
    }

    private User getAuthenticatedUser(String email) {

        return userRepository.findByEmail(email)
                .orElseThrow(() ->
                        new ResourceNotFoundException(
                                "Authenticated user not found"));
    }
}
