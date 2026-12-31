package io.el12stu.relamind.agent.task;

import org.springframework.http.CacheControl;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.http.codec.ServerSentEvent;
import org.springframework.web.bind.annotation.*;
import reactor.core.publisher.Flux;
import reactor.core.publisher.Mono;
import reactor.core.scheduler.Schedulers;

import java.time.Duration;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.atomic.AtomicLong;

import static io.el12stu.relamind.agent.task.PersonalTask.*;

@RestController
@RequestMapping("/tasks")
public class TaskController {
    private final TaskService tasks;

    public TaskController(TaskService tasks) {
        this.tasks = tasks;
    }

    @PostMapping
    @ResponseStatus(HttpStatus.ACCEPTED)
    public View create(@RequestBody Input input) {
        return tasks.create(input);
    }

    @GetMapping
    public List<View> list() {
        return tasks.list();
    }

    @GetMapping("/video-status")
    public Map<String, Object> videoStatus() {
        return tasks.videoStatus();
    }

    @GetMapping("/{id}")
    public View get(@PathVariable UUID id) {
        return tasks.get(id);
    }

    @GetMapping(path = "/{id}/events", produces = MediaType.TEXT_EVENT_STREAM_VALUE)
    public Flux<ServerSentEvent<Event>> events(@PathVariable UUID id,
            @RequestHeader(name = "Last-Event-ID", required = false) Long lastEventId) {
        tasks.get(id);
        return Flux.defer(() -> {
            AtomicLong cursor = new AtomicLong(lastEventId == null ? 0 : Math.max(0, lastEventId));
            return Flux.interval(Duration.ZERO, Duration.ofMillis(850)).onBackpressureDrop()
                    .concatMap(tick -> Mono.fromCallable(() -> tasks.events(id, cursor.get()))
                            .subscribeOn(Schedulers.boundedElastic()))
                    .concatMapIterable(batch -> batch)
                    .map(event -> {
                        cursor.set(event.sequence());
                        return ServerSentEvent.builder(event).id(Long.toString(event.sequence())).build();
                    })
                    .takeUntil(event -> switch (event.data().type()) {
                        case "task.completed", "task.failed", "task.cancelled", "task.outcome_unknown" -> true;
                        default -> false;
                    }).take(Duration.ofSeconds(24));
        });
    }

    @PostMapping("/{id}/approval")
    public View approve(@PathVariable UUID id, @RequestBody Approval approval) {
        return tasks.approve(id, approval.version());
    }

    @PostMapping("/{id}/cancel")
    public View cancel(@PathVariable UUID id) {
        return tasks.cancel(id);
    }

    @GetMapping(path = "/{id}/video", produces = "video/mp4")
    public ResponseEntity<org.springframework.core.io.ByteArrayResource> video(@PathVariable UUID id) {
        return ResponseEntity.ok().cacheControl(CacheControl.noStore())
                .body(new org.springframework.core.io.ByteArrayResource(tasks.artifact(id)));
    }

    @ExceptionHandler(IllegalArgumentException.class)
    @ResponseStatus(HttpStatus.BAD_REQUEST)
    public Map<String, String> badInput(IllegalArgumentException exception) {
        return Map.of("message", exception.getMessage() == null ? "任务参数有误" : exception.getMessage());
    }

    public record Approval(UUID version) {}
}
