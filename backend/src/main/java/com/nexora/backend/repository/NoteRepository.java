package com.nexora.backend.repository;

import java.util.List;
import java.util.Optional;

import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.EntityGraph;
import org.springframework.data.jpa.repository.JpaRepository;

import com.nexora.backend.entity.Note;

public interface NoteRepository extends JpaRepository<Note, Long> {

    @EntityGraph(attributePaths = {
            "customer",
            "createdBy",
            "updatedBy"
    })
    Page<Note> findByCustomerIdAndDeletedFalse(
            Long customerId,
            Pageable pageable);

    @EntityGraph(attributePaths = {
            "customer",
            "createdBy",
            "updatedBy"
    })
    Page<Note> findByCustomerIdAndDeletedFalseAndContentContainingIgnoreCase(
            Long customerId,
            String content,
            Pageable pageable);

    @EntityGraph(attributePaths = {
            "customer",
            "createdBy",
            "updatedBy"
    })
    Optional<Note> findByIdAndDeletedFalse(Long id);

    boolean existsByIdAndCustomerIdAndDeletedFalse(
            Long id,
            Long customerId);

    @EntityGraph(attributePaths = {
            "customer",
            "createdBy",
            "updatedBy"
    })
    List<Note> findByCustomerIdAndDeletedFalseOrderByCreatedAtDesc(
            Long customerId);

}