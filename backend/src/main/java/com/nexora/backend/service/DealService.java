
package com.nexora.backend.service;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.List;

import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import com.nexora.backend.entity.Customer;
import com.nexora.backend.entity.Deal;
import com.nexora.backend.entity.DealStage;
import com.nexora.backend.entity.User;
import com.nexora.backend.exception.ResourceNotFoundException;
import com.nexora.backend.repository.CustomerRepository;
import com.nexora.backend.repository.DealRepository;
import com.nexora.backend.repository.UserRepository;

@Service
public class DealService {

    private final DealRepository dealRepository;
    private final CustomerRepository customerRepository;
    private final UserRepository userRepository;

    public DealService(
            DealRepository dealRepository,
            CustomerRepository customerRepository,
            UserRepository userRepository) {

        this.dealRepository = dealRepository;
        this.customerRepository = customerRepository;
        this.userRepository = userRepository;
    }

    public List<Deal> getAllDeals() {
        return dealRepository.findAll();
    }

    public Deal getDealById(Long dealId) {
        return dealRepository.findById(dealId)
                .orElseThrow(() ->
                        new ResourceNotFoundException("Deal not found"));
    }

    public List<Deal> getDealsByCustomer(Long customerId) {

        if (!customerRepository.existsById(customerId)) {
            throw new ResourceNotFoundException("Customer not found");
        }

        return dealRepository
                .findByCustomerIdOrderByCreatedAtDesc(customerId);
    }

    public List<Deal> getDealsByUser(Long userId) {
        return dealRepository
                .findByAssignedToIdOrderByCreatedAtDesc(userId);
    }

    public List<Deal> getDealsByStage(DealStage stage) {
        return dealRepository
                .findByStageOrderByCreatedAtDesc(stage);
    }

    @Transactional
    public Deal createDeal(
            String title,
            BigDecimal value,
            Long customerId,
            Long assignedToId,
            String description) {

        Customer customer = customerRepository.findById(customerId)
                .orElseThrow(() ->
                        new ResourceNotFoundException("Customer not found"));

        User assignedTo = null;

        if (assignedToId != null) {
            assignedTo = userRepository.findById(assignedToId)
                    .orElseThrow(() ->
                            new ResourceNotFoundException("User not found"));
        }

        LocalDateTime now = LocalDateTime.now();

        Deal deal = new Deal();
        deal.setTitle(title);
        deal.setValue(value);
        deal.setStage(DealStage.LEAD);
        deal.setCustomer(customer);
        deal.setAssignedTo(assignedTo);
        deal.setDescription(description);
        deal.setCreatedAt(now);
        deal.setUpdatedAt(now);

        return dealRepository.save(deal);
    }

    @Transactional
    public Deal updateDealStage(Long dealId, DealStage stage) {

        Deal deal = getDealById(dealId);
        deal.setStage(stage);
        deal.setUpdatedAt(LocalDateTime.now());

        return dealRepository.save(deal);
    }
}
