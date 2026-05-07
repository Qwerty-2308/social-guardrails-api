package com.grid07.social.controller;

import com.grid07.social.dto.CreateCommentRequest;
import com.grid07.social.dto.CreatePostRequest;
import com.grid07.social.dto.LikeRequest;
import com.grid07.social.entity.Comment;
import com.grid07.social.entity.Post;
import com.grid07.social.service.CommentService;
import com.grid07.social.service.PostService;
import com.grid07.social.service.ViralityService;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

import java.util.Map;

@RestController
@RequestMapping("/api/posts")
@RequiredArgsConstructor
public class PostController {

    private final PostService postService;
    private final CommentService commentService;
    private final ViralityService viralityService;

    @PostMapping
    public ResponseEntity<Post> createPost(@Valid @RequestBody CreatePostRequest request) {
        Post post = postService.createPost(request);
        return ResponseEntity.status(HttpStatus.CREATED).body(post);
    }

    @PostMapping("/{postId}/comments")
    public ResponseEntity<Comment> addComment(
            @PathVariable Long postId,
            @Valid @RequestBody CreateCommentRequest request) {
        Comment comment = commentService.addComment(postId, request);
        return ResponseEntity.status(HttpStatus.CREATED).body(comment);
    }

    @PostMapping("/{postId}/like")
    public ResponseEntity<Map<String, Object>> likePost(
            @PathVariable Long postId,
            @Valid @RequestBody LikeRequest request) {
        Map<String, Object> result = postService.likePost(postId, request);
        return ResponseEntity.ok(result);
    }

    @GetMapping("/{postId}/virality")
    public ResponseEntity<Map<String, Object>> getViralityScore(@PathVariable Long postId) {
        Long score = viralityService.getScore(postId);
        return ResponseEntity.ok(Map.of("postId", postId, "viralityScore", score));
    }
}
