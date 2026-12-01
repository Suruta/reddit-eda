package com.reddit.content.post;

import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;

import lombok.RequiredArgsConstructor;

@Component("postSecurity")
@RequiredArgsConstructor
public class PostSecurity {

    private final PostRepository postRepository;

    @Transactional(readOnly = true)
    public boolean isOwner(Long postId, String username) {
        return postRepository.findById(postId)
                .map(p -> username.equals(p.getAuthorUsername()))
                .orElse(false);
    }
}
