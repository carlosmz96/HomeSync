
package com.homesync.task.service;

import java.time.OffsetDateTime;
import java.util.ArrayList;
import java.util.List;
import java.util.UUID;

import jakarta.persistence.criteria.Predicate;

import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Pageable;
import org.springframework.data.domain.Sort;
import org.springframework.data.jpa.domain.Specification;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.server.ResponseStatusException;

import com.homesync.household.service.HouseholdService;
import com.homesync.task.dto.TaskOccurrenceResponse;
import com.homesync.task.entity.TaskOccurrence;
import com.homesync.task.entity.TaskOccurrenceStatus;
import com.homesync.task.repository.TaskOccurrenceRepository;
import com.homesync.task.repository.TaskRepository;

import lombok.RequiredArgsConstructor;

@Service
@RequiredArgsConstructor
@Transactional(readOnly = true)
public class TaskOccurrenceQueryService {

    private static final int MAX_PAGE_SIZE = 100;

    private final TaskOccurrenceRepository taskOccurrenceRepository;
    private final TaskRepository taskRepository;
    private final HouseholdService householdService;

    public Page<TaskOccurrenceResponse> getOccurrences(
            UUID householdId,
            UUID taskId,
            TaskOccurrenceStatus status,
            OffsetDateTime fromDate,
            OffsetDateTime toDate,
            int page,
            int size) {

        validatePagination(page, size);
        validateDateRange(fromDate, toDate);

        householdService.getHouseholdById(householdId);

        taskRepository.findByIdAndHouseholdIdAndArchivedAtIsNull(
                taskId,
                householdId).orElseThrow(
                        () -> new ResponseStatusException(
                                HttpStatus.NOT_FOUND,
                                "Tarea no encontrada."));

        Pageable pageable = PageRequest.of(
                page,
                size,
                Sort.by(
                        Sort.Order.asc("startsAt"),
                        Sort.Order.asc("id")));

        Specification<TaskOccurrence> specification = (root, query, criteriaBuilder) -> {

            List<Predicate> predicates = new ArrayList<>();

            predicates.add(criteriaBuilder.equal(
                    root.get("householdId"), householdId));

            predicates.add(criteriaBuilder.equal(
                    root.get("taskId"), taskId));

            if (status != null) {
                predicates.add(criteriaBuilder.equal(
                        root.get("status"), status));
            }

            if (fromDate != null) {
                predicates.add(criteriaBuilder.greaterThanOrEqualTo(
                        root.<OffsetDateTime>get("startsAt"), fromDate));
            }

            if (toDate != null) {
                predicates.add(criteriaBuilder.lessThanOrEqualTo(
                        root.<OffsetDateTime>get("startsAt"), toDate));
            }

            return criteriaBuilder.and(
                    predicates.toArray(new Predicate[0]));
        };

        return taskOccurrenceRepository.findAll(specification, pageable)
                .map(TaskOccurrenceResponse::from);
    }

    private void validatePagination(int page, int size) {

        if (page < 0) {
            throw new ResponseStatusException(
                    HttpStatus.BAD_REQUEST,
                    "La página no puede ser negativa.");
        }

        if (size < 1 || size > MAX_PAGE_SIZE) {
            throw new ResponseStatusException(
                    HttpStatus.BAD_REQUEST,
                    "El tamaño de página debe estar entre 1 y " + MAX_PAGE_SIZE + ".");
        }
    }

    private void validateDateRange(
            OffsetDateTime fromDate,
            OffsetDateTime toDate) {

        if (fromDate != null && toDate != null && fromDate.isAfter(toDate)) {
            throw new ResponseStatusException(
                    HttpStatus.BAD_REQUEST,
                    "La fecha inicial no puede ser posterior a la fecha final.");
        }
    }

}
