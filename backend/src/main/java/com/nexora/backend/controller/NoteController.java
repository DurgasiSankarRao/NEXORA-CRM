package com.nexora.backend.controller;

import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Pageable;
import org.springframework.data.domain.Sort;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import com.nexora.backend.entity.Note;
import com.nexora.backend.service.NoteService;

import jakarta.validation.Valid;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.PositiveOrZero;
import jakarta.validation.constraints.Size;

@RestController
@RequestMapping("/api/customers/{customerId}/notes")
public class NoteController {

    private final NoteService noteService;

    public NoteController(NoteService noteService) {

        this.noteService = noteService;
    }

    public record NoteRequest(

            @NotBlank(message = "Note content is required")
            @Size(
                    max = 5000,
                    message = "Note content must not exceed 5000 characters")
            String content) {

    }

    public record NoteUpdateRequest(

            @NotBlank(message = "Note content is required")
            @Size(
                    max = 5000,
                    message = "Note content must not exceed 5000 characters")
            String content,

            @NotNull(message = "Note version is required")
            @PositiveOrZero(message = "Note version must be non-negative")
            Long version) {

    }

    @GetMapping
    public Page<NoteResponse> getCustomerNotes(
            @PathVariable Long customerId,
            @RequestParam(required = false) String search,
            @RequestParam(defaultValue = "0") int page,
            @RequestParam(defaultValue = "10") int size) {

        if (page < 0 || size < 1 || size > 100) {

            throw new IllegalArgumentException(
                    "Page must be non-negative and size must be between 1 and 100");
        }

        Pageable pageable = PageRequest.of(
                page,
                size,
                Sort.by(
                        Sort.Direction.DESC,
                        "createdAt",
                        "id"));

        return noteService
                .getCustomerNotes(
                        customerId,
                        search,
                        pageable)
                .map(NoteResponse::new);
    }

    @GetMapping("/{noteId}")
    public NoteResponse getNote(
            @PathVariable Long customerId,
            @PathVariable Long noteId) {

        Note note = noteService.getNoteById(
                customerId,
                noteId);

        return new NoteResponse(note);
    }

    @PostMapping
    public ResponseEntity<NoteResponse> createNote(
            @PathVariable Long customerId,
            @Valid @RequestBody NoteRequest request) {

        Note note = noteService.createNote(
                customerId,
                request.content());

        return ResponseEntity
                .status(HttpStatus.CREATED)
                .body(new NoteResponse(note));
    }

    @PutMapping("/{noteId}")
    public NoteResponse updateNote(
            @PathVariable Long customerId,
            @PathVariable Long noteId,
            @Valid @RequestBody NoteUpdateRequest request) {

        Note note = noteService.updateNote(
                customerId,
                noteId,
                request.content(),
                request.version());

        return new NoteResponse(note);
    }

    @DeleteMapping("/{noteId}")
    public ResponseEntity<Void> deleteNote(
            @PathVariable Long customerId,
            @PathVariable Long noteId,
            @RequestParam(required = false) Long version) {

        noteService.deleteNote(
                customerId,
                noteId,
                version);

        return ResponseEntity
                .noContent()
                .build();
    }

}