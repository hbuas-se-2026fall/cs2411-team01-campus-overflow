package com.campusoverflow.qa.application.command;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import com.campusoverflow.qa.api.event.CommentPostedEvent;
import com.campusoverflow.qa.application.fake.QaTestFixtures.InMemoryAnswers;
import com.campusoverflow.qa.application.fake.QaTestFixtures.InMemoryQuestions;
import com.campusoverflow.qa.application.fake.QaTestFixtures.RecordingEvents;
import com.campusoverflow.qa.domain.Answer;
import com.campusoverflow.qa.domain.Comment;
import com.campusoverflow.qa.domain.CommentRepository;
import com.campusoverflow.qa.domain.MarkdownBody;
import com.campusoverflow.qa.domain.Question;
import com.campusoverflow.qa.domain.TargetType;
import com.campusoverflow.qa.domain.Tags;
import com.campusoverflow.qa.domain.Title;
import com.campusoverflow.shared.domain.BusinessRuleException;
import com.campusoverflow.shared.domain.NotFoundException;
import com.campusoverflow.shared.security.Actor;
import com.campusoverflow.shared.security.Role;
import java.time.Clock;
import java.time.Instant;
import java.time.ZoneOffset;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.concurrent.atomic.AtomicLong;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

/** 评论用例编排测试：对象解析、父评论校验、层级与跨对象约束、事件发布。 */
class CommentServiceTest {

    private static final Instant NOW = Instant.parse("2026-10-08T06:00:00Z");
    private final Clock clock = Clock.fixed(NOW, ZoneOffset.UTC);

    private final InMemoryComments comments = new InMemoryComments();
    private final InMemoryQuestions questions = new InMemoryQuestions();
    private final InMemoryAnswers answers = new InMemoryAnswers();
    private final RecordingEvents events = new RecordingEvents();

    private final Actor ming = new Actor(1, "小明", Role.STUDENT);
    private CommentService service;
    private long questionId;
    private long answerId;

    @BeforeEach
    void setUp() {
        service = new CommentService(comments, questions, answers, events, clock);
        Question q = questions.save(Question.post(ming.userId(), 100L,
                new Title("红黑树插入后为什么必须旋转？"),
                MarkdownBody.ofQuestion("变色为什么不够？希望有直观解释，最好能给出一个反例。"),
                Tags.of(List.of("数据结构", "红黑树")), NOW));
        questionId = q.id();
        Answer a = answers.save(Answer.submit(q, 2, MarkdownBody.ofAnswer("关键在于黑高不变量。"), NOW));
        answerId = a.id();
    }

    @Test
    @DisplayName("评论挂在问题下：发布事件并携带问题 ID")
    void commentOnQuestionPublishesEvent() {
        long id = service.post(ming, new PostCommentCommand(TargetType.QUESTION, questionId, null, "同意这个观点。"));

        List<CommentPostedEvent> posted = events.ofType(CommentPostedEvent.class);
        assertThat(posted).hasSize(1);
        assertThat(posted.get(0).commentId()).isEqualTo(id);
        assertThat(posted.get(0).questionId()).isEqualTo(questionId);
        assertThat(posted.get(0).authorId()).isEqualTo(ming.userId());
    }

    @Test
    @DisplayName("评论挂在回答下：解析出所属问题 ID")
    void commentOnAnswerResolvesQuestionId() {
        long id = service.post(ming, new PostCommentCommand(TargetType.ANSWER, answerId, null, "补充一下边界条件。"));

        List<CommentPostedEvent> posted = events.ofType(CommentPostedEvent.class);
        assertThat(posted).hasSize(1);
        assertThat(posted.get(0).questionId()).isEqualTo(questionId);
        assertThat(posted.get(0).commentId()).isEqualTo(id);
    }

    @Test
    @DisplayName("父评论不存在：抛出 QA-4003")
    void missingParentRejected() {
        assertThatThrownBy(() -> service.post(ming,
                new PostCommentCommand(TargetType.QUESTION, questionId, 999L, "回复一条不存在的评论。")))
                .isInstanceOf(NotFoundException.class)
                .extracting(ex -> ((NotFoundException) ex).code()).isEqualTo("QA-4003");
    }

    @Test
    @DisplayName("问题不存在：抛出 QA-4001")
    void missingQuestionRejected() {
        assertThatThrownBy(() -> service.post(ming,
                new PostCommentCommand(TargetType.QUESTION, 404L, null, "评论。")))
                .isInstanceOf(NotFoundException.class)
                .extracting(ex -> ((NotFoundException) ex).code()).isEqualTo("QA-4001");
    }

    @Test
    @DisplayName("回答不存在：抛出 QA-4002")
    void missingAnswerRejected() {
        assertThatThrownBy(() -> service.post(ming,
                new PostCommentCommand(TargetType.ANSWER, 404L, null, "评论。")))
                .isInstanceOf(NotFoundException.class)
                .extracting(ex -> ((NotFoundException) ex).code()).isEqualTo("QA-4002");
    }

    @Test
    @DisplayName("一级评论下允许二级回复")
    void replyOnTopLevelCommentSucceeds() {
        long parentId = service.post(ming,
                new PostCommentCommand(TargetType.QUESTION, questionId, null, "一级评论。"));

        long replyId = service.post(ming,
                new PostCommentCommand(TargetType.QUESTION, questionId, parentId, "二级回复。"));

        Comment reply = comments.findById(replyId).orElseThrow();
        assertThat(reply.parentId()).isEqualTo(parentId);
        assertThat(events.ofType(CommentPostedEvent.class)).hasSize(2);
    }

    @Test
    @DisplayName("不允许三级回复：抛出 QA-1007")
    void thirdLevelReplyRejected() {
        long parentId = service.post(ming,
                new PostCommentCommand(TargetType.QUESTION, questionId, null, "一级评论。"));
        long replyId = service.post(ming,
                new PostCommentCommand(TargetType.QUESTION, questionId, parentId, "二级回复。"));

        assertThatThrownBy(() -> service.post(ming,
                new PostCommentCommand(TargetType.QUESTION, questionId, replyId, "三级回复。")))
                .isInstanceOf(BusinessRuleException.class)
                .extracting(ex -> ((BusinessRuleException) ex).code()).isEqualTo("QA-1007");
    }

    @Test
    @DisplayName("回复必须指向同一对象：跨问题/回答回复抛出 QA-1007")
    void crossTargetReplyRejected() {
        long parentId = service.post(ming,
                new PostCommentCommand(TargetType.QUESTION, questionId, null, "挂在问题下的评论。"));

        assertThatThrownBy(() -> service.post(ming,
                new PostCommentCommand(TargetType.ANSWER, answerId, parentId, "跨对象回复。")))
                .isInstanceOf(BusinessRuleException.class)
                .extracting(ex -> ((BusinessRuleException) ex).code()).isEqualTo("QA-1007");
    }

    static final class InMemoryComments implements CommentRepository {
        private final Map<Long, Comment> store = new HashMap<>();
        private final AtomicLong sequence = new AtomicLong();

        @Override
        public Optional<Comment> findById(long id) {
            return Optional.ofNullable(store.get(id));
        }

        @Override
        public Comment save(Comment comment) {
            if (comment.id() == null) {
                comment.assignId(sequence.incrementAndGet());
            }
            store.put(comment.id(), comment);
            return comment;
        }
    }
}
