package com.nitai.repository;

import java.util.List;

import com.nitai.entity.ActivityEvent;
import org.springframework.data.jpa.repository.JpaRepository;

public interface ActivityEventRepository extends JpaRepository<ActivityEvent, Long> {

    List<ActivityEvent> findTop100ByOrderByCreatedAtDescIdDesc();
}
