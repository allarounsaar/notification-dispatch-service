package com.example.homework.notification.service;

import java.time.Clock;
import java.util.List;
import java.util.Locale;
import java.util.UUID;

import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.web.server.ResponseStatusException;

import com.example.homework.notification.dto.BlockedRecipientRequest;
import com.example.homework.notification.dto.BlockedRecipientResponse;
import com.example.homework.notification.model.BlockedRecipient;
import com.example.homework.notification.repository.BlockedRecipientRepository;

@Service
public class BlockedRecipientService {

  private final BlockedRecipientRepository repository;

  private final Clock clock;

  public BlockedRecipientService(BlockedRecipientRepository repository, Clock clock) {
    this.repository = repository;
    this.clock = clock;
  }

  public boolean isBlocked(String target) {
    return repository.existsByTarget(normalize(target));
  }

  public List<BlockedRecipientResponse> getAll() {
    return repository.findAll().stream().map(BlockedRecipientResponse::from).toList();
  }

  public BlockedRecipientResponse block(BlockedRecipientRequest request) {
    String target = normalize(request.target());
    if (repository.existsByTarget(target)) {
      throw new ResponseStatusException(HttpStatus.CONFLICT, "Recipient is already blocked.");
    }
    return BlockedRecipientResponse.from(
        repository.save(BlockedRecipient.create(target, request.reason(), clock.instant())));
  }

  public void unblock(UUID id) {
    repository.deleteById(id);
  }

  private static String normalize(String target) {
    return target.strip().toLowerCase(Locale.ROOT);
  }
}
