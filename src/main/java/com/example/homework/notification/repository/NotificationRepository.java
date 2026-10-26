package com.example.homework.notification.repository;

import java.time.Instant;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

import org.springframework.data.jdbc.repository.query.Query;
import org.springframework.data.repository.ListCrudRepository;

import com.example.homework.notification.model.Notification;

public interface NotificationRepository extends ListCrudRepository<Notification, UUID> {

  long countByTargetAndCreatedAtGreaterThanEqual(String target, Instant since);

  @Query("""
      select count(*) = :count
      from (select status from notification where status in ('SENT', 'FAILED') order by id desc limit :count) last_completed
      where status = 'FAILED'
      """)
  boolean hasLastSendsAllFailed(int count);

  List<Notification> findTop20ByOrderByIdDesc();

  Optional<Notification> findFirstByOrderByIdDesc();
}
