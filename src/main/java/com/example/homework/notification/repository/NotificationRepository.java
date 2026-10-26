package com.example.homework.notification.repository;

import java.time.Instant;
import java.util.UUID;

import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jdbc.repository.query.Query;
import org.springframework.data.repository.ListCrudRepository;

import com.example.homework.notification.model.Notification;
import com.example.homework.notification.model.NotificationChannel;

public interface NotificationRepository extends ListCrudRepository<Notification, UUID> {

  long countByTargetAndCreatedAtGreaterThanEqual(String target, Instant since);

  @Query("""
      select count(*) = :count and max(updated_at) >= :since
      from (select status, updated_at from notification where channel = :channel and status in ('SENT', 'FAILED') order by id desc limit :count) last_completed
      where status = 'FAILED'
      """)
  boolean hasLastSendsAllFailedSince(NotificationChannel channel, int count, Instant since);

  Page<Notification> findAllByOrderByIdDesc(Pageable pageable);
}
