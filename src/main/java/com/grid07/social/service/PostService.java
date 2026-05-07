package com.grid07.social.service;

import com.grid07.social.dto.CreatePostRequest;
import com.grid07.social.dto.LikeRequest;
import com.grid07.social.entity.Post;
import com.grid07.social.enums.AuthorType;
import com.grid07.social.enums.InteractionType;
import com.grid07.social.exception.ResourceNotFoundException;
import com.grid07.social.repository.BotRepository;
import com.grid07.social.repository.PostRepository;
import com.grid07.social.repository.UserRepository;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.Map;

@Service
@RequiredArgsConstructor
@Slf4j
public class PostService {

    private final PostRepository postRepository;
    private final UserRepository userRepository;
    private final BotRepository botRepository;
    private final ViralityService viralityService;

    @Transactional
    public Post createPost(CreatePostRequest request) {
        validateAuthor(request.authorId(), request.authorType());

        Post post = Post.builder()
                .authorId(request.authorId())
                .authorType(request.authorType())
                .content(request.content())
                .build();

        return postRepository.save(post);
    }

    @Transactional
    public Map<String, Object> likePost(Long postId, LikeRequest request) {
        Post post = postRepository.findById(postId)
                .orElseThrow(() -> new ResourceNotFoundException("Post not found: " + postId));

        validateAuthor(request.authorId(), request.authorType());

        InteractionType type = request.authorType() == AuthorType.USER
                ? InteractionType.HUMAN_LIKE
                : InteractionType.BOT_REPLY;

        viralityService.updateScore(postId, type);
        Long newScore = viralityService.getScore(postId);

        return Map.of(
                "postId", postId,
                "viralityScore", newScore,
                "message", "Post liked successfully"
        );
    }

    private void validateAuthor(Long authorId, AuthorType type) {
        if (type == AuthorType.USER) {
            userRepository.findById(authorId)
                    .orElseThrow(() -> new ResourceNotFoundException("User not found: " + authorId));
        } else {
            botRepository.findById(authorId)
                    .orElseThrow(() -> new ResourceNotFoundException("Bot not found: " + authorId));
        }
    }
}
