package io.el12stu.relamind.agent.task;

import jakarta.annotation.PreDestroy;
import lombok.extern.slf4j.Slf4j;
import org.springframework.scheduling.annotation.EnableScheduling;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;

import java.util.concurrent.Executors;
import java.util.concurrent.TimeUnit;

import static io.el12stu.relamind.agent.task.PersonalTask.*;

@Slf4j
@Component
@EnableScheduling
public class TaskWorker {
    private final TaskStore store;
    private final PersonalReviewAgent review;
    private final VideoTaskGraph video;
    private final java.util.concurrent.ExecutorService reviewExecutor = Executors.newVirtualThreadPerTaskExecutor();

    TaskWorker(TaskStore store, PersonalReviewAgent review, VideoTaskGraph video) {
        this.store = store;
        this.review = review;
        this.video = video;
    }

    @Scheduled(fixedDelay = 750, initialDelay = 1000)
    void processNext() {
        store.claim().ifPresent(work -> {
            try {
                if (work.input().kind() == Kind.MEMORY_VIDEO) {
                    video.run(work);
                } else {
                    var run = reviewExecutor.submit(() -> review.run(work));
                    try {
                        store.completeReview(work, run.get(3, TimeUnit.MINUTES));
                    } finally {
                        if (!run.isDone()) run.cancel(true);
                    }
                }
            } catch (Exception exception) {
                log.warn("Personal task {} failed ({})", work.id(), exception.getClass().getSimpleName());
                store.fail(work, "任务未完成，请检查模型配置或调整资料范围后重试");
            }
        });
    }

    @PreDestroy
    void close() {
        reviewExecutor.shutdownNow();
    }
}
