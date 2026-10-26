package com.example.homework.notification.controller;

import java.util.List;
import java.util.UUID;

import jakarta.validation.Valid;

import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

import com.example.homework.notification.dto.BlockedRecipientRequest;
import com.example.homework.notification.dto.BlockedRecipientResponse;
import com.example.homework.notification.service.BlockedRecipientService;

@RestController
@RequestMapping("/api/v1/blocked-recipients")
public class BlockedRecipientController {

  private final BlockedRecipientService blockedRecipientService;

  public BlockedRecipientController(BlockedRecipientService blockedRecipientService) {
    this.blockedRecipientService = blockedRecipientService;
  }

  @GetMapping
  public List<BlockedRecipientResponse> list() {
    return blockedRecipientService.getAll();
  }

  @PostMapping
  @ResponseStatus(HttpStatus.CREATED)
  public BlockedRecipientResponse block(@Valid @RequestBody BlockedRecipientRequest request) {
    return blockedRecipientService.block(request);
  }

  @DeleteMapping("/{id}")
  @ResponseStatus(HttpStatus.NO_CONTENT)
  public void unblock(@PathVariable UUID id) {
    blockedRecipientService.unblock(id);
  }
}
