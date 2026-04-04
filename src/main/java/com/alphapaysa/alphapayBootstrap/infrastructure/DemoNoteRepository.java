package com.alphapaysa.alphapayBootstrap.infrastructure;

import com.alphapaysa.alphapayBootstrap.domain.DemoNote;
import org.springframework.data.jpa.repository.JpaRepository;

public interface DemoNoteRepository extends JpaRepository<DemoNote, Long> {}
