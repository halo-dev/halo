package run.halo.app.core.endpoint.console;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.test.web.reactive.server.WebTestClient;
import reactor.core.publisher.Mono;
import run.halo.app.content.comment.CommentQuery;
import run.halo.app.content.comment.CommentService;
import run.halo.app.content.comment.CommentStatusCounts;
import run.halo.app.content.comment.ReplyService;

@ExtendWith(MockitoExtension.class)
class CommentEndpointTest {

    @Mock
    CommentService commentService;

    @Mock
    ReplyService replyService;

    WebTestClient webTestClient;

    @BeforeEach
    void setUp() {
        webTestClient = WebTestClient.bindToRouterFunction(new CommentEndpoint(commentService, replyService).endpoint())
                .build();
    }

    @Test
    void getCommentStatusCounts() {
        when(commentService.getStatusCounts(any(CommentQuery.class)))
                .thenReturn(Mono.just(new CommentStatusCounts(10, 6, 4)));

        webTestClient
                .get()
                .uri(uriBuilder -> uriBuilder
                        .path("/comments/stats")
                        .queryParam("labelSelector", "content.halo.run/deleted=false")
                        .queryParam("keyword", "halo")
                        .queryParam("ownerKind", "User")
                        .queryParam("ownerName", "alice")
                        .build())
                .exchange()
                .expectStatus()
                .isOk()
                .expectBody()
                .jsonPath("$.all")
                .isEqualTo(10)
                .jsonPath("$.approved")
                .isEqualTo(6)
                .jsonPath("$.pending")
                .isEqualTo(4);

        var queryCaptor = ArgumentCaptor.forClass(CommentQuery.class);
        verify(commentService).getStatusCounts(queryCaptor.capture());
        var query = queryCaptor.getValue();
        assertThat(query.getLabelSelector()).containsExactly("content.halo.run/deleted=false");
        assertThat(query.getKeyword()).isEqualTo("halo");
        assertThat(query.getOwnerKind()).isEqualTo("User");
        assertThat(query.getOwnerName()).isEqualTo("alice");
    }
}
