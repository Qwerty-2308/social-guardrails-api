package com.grid07.social.service;

import com.grid07.social.dto.CreateCommentRequest;
import com.grid07.social.entity.Comment;
import com.grid07.social.entity.Post;
import com.grid07.social.entity.Bot;
import com.grid07.social.enums.AuthorType;
import com.grid07.social.enums.InteractionType;
import com.grid07.social.exception.ResourceNotFoundException;
import com.grid07.social.repository.BotRepository;
import com.grid07.social.repository.CommentRepository;
import com.grid07.social.repository.PostRepository;
import com.grid07.social.repository.UserRepository;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
@RequiredArgsConstructor
@Slf4j
public class CommentService {

    private final CommentRepository commentRepository;
    private final PostRepository postRepository;
    private final UserRepository userRepository;
    private final BotRepository botRepository;
    private final GuardrailService guardrailService;
    private final ViralityService viralityService;
    private final NotificationService notificationService;

    /**
     * Adds a comment to a post, enforcing all Redis guardrails before committing to DB.
     * Order: Redis gates first → DB write last (per assignment: "DB transactions only committed
     * if Redis guardrails allow the action").
     */
    @Transactional
    public Comment addComment(Long postId, CreateCommentRequest request) {
        Post post = postRepository.findById(postId)
                .orElseThrow(() -> new ResourceNotFoundException("Post not found: " + postId));

        int depthLevel = resolveDepthLevel(request.parentCommentId());

        if (request.authorType() == AuthorType.BOT) {
            Bot bot = botRepository.findById(request.authorId())
                    .orElseThrow(() -> new ResourceNotFoundException("Bot not found: " + request.authorId()));

            // Guardrail 1: Vertical cap — check depth before incrementing bot count
            guardrailService.checkDepthLevel(depthLevel);

            // Guardrail 2: Horizontal cap — atomic INCR, reject if > 100
            guardrailService.checkAndIncrementBotCount(postId);

            // Guardrail 3: Cooldown cap — only if post author is a human
            if (post.getAuthorType() == AuthorType.USER) {
                guardrailService.checkAndSetCooldown(request.authorId(), post.getAuthorId());
            }

            // All guardrails passed — persist comment
            Comment comment = buildComment(postId, request, depthLevel);
            Comment saved = commentRepository.save(comment);

            // Update virality score (+1 for bot reply)
            viralityService.updateScore(postId, InteractionType.BOT_REPLY);

            // Notify post owner if they are a human
            if (post.getAuthorType() == AuthorType.USER) {
                notificationService.notifyUser(post.getAuthorId(), "Bot " + bot.getName());
            }

            return saved;

        } else {
            // Human comment
            userRepository.findById(request.authorId())
                    .orElseThrow(() -> new ResourceNotFoundException("User not found: " + request.authorId()));

            Comment comment = buildComment(postId, request, depthLevel);
            Comment saved = commentRepository.save(comment);

            // Update virality score (+50 for human comment)
            viralityService.updateScore(postId, InteractionType.HUMAN_COMMENT);

            return saved;
        }
    }

    private int resolveDepthLevel(Long parentCommentId) {
        if (parentCommentId == null) {
            return 0;
        }
        Comment parent = commentRepository.findById(parentCommentId)
                .orElseThrow(() -> new ResourceNotFoundException("Parent comment not found: " + parentCommentId));
        return parent.getDepthLevel() + 1;
    }

    private Comment buildComment(Long postId, CreateCommentRequest request, int depthLevel) {
        return Comment.builder()
                .postId(postId)
                .authorId(request.authorId())
                .authorType(request.authorType())
                .content(request.content())
                .depthLevel(depthLevel)
                .parentCommentId(request.parentCommentId())
                .build();
    }
}
