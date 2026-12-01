package com.reddit.vote.knownpost;

import org.springframework.data.jpa.repository.JpaRepository;

public interface KnownPostRepository extends JpaRepository<KnownPost, Long> {
}
