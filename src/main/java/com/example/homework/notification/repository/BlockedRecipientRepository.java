package com.example.homework.notification.repository;

import java.util.UUID;

import org.springframework.data.repository.ListCrudRepository;

import com.example.homework.notification.model.BlockedRecipient;

public interface BlockedRecipientRepository extends ListCrudRepository<BlockedRecipient, UUID> {

  boolean existsByTarget(String target);
}
