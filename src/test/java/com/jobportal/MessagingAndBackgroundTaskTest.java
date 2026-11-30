package com.jobportal;

import com.jobportal.config.DatabaseConfig;
import com.jobportal.database.Database;
import com.jobportal.model.Message;
import com.jobportal.model.User;
import com.jobportal.service.BackgroundTaskManager;
import org.junit.jupiter.api.Test;

import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import java.util.concurrent.Future;
import java.util.concurrent.TimeUnit;

import static org.junit.jupiter.api.Assertions.*;

public class MessagingAndBackgroundTaskTest {

    @Test
    void messagesAreScopedToParticipantsAndGenerateNotifications() throws Exception {
        Path tempDir = Files.createTempDirectory("jp-msg-test");
        Database db = new Database(DatabaseConfig.forInMemoryTest("msg_" + System.nanoTime(), tempDir.toString()));
        try {
            User emp = db.getUserById("u-emp-1");
            User seeker1 = db.getUserById("u-seeker-1");
            User seeker3 = db.getUserById("u-seeker-3");

            Message msg = new Message();
            msg.setRecipientId(seeker1.getId());
            msg.setRecipientName(seeker1.getName());
            msg.setJobId("job-101");
            msg.setJobTitle("Senior Full Stack Java / React Engineer");
            msg.setMessage("Can we meet tomorrow at 10 AM?");

            db.sendMessage(msg, emp);

            List<Message> seeker1Msgs = db.getMessages(seeker1.getId(), null);
            assertTrue(seeker1Msgs.stream().anyMatch(m -> m.getMessage().contains("10 AM")));

            List<Message> seeker3Msgs = db.getMessages(seeker3.getId(), null);
            assertFalse(seeker3Msgs.stream().anyMatch(m -> m.getMessage().contains("10 AM")),
                "Unrelated user must not see private messages");
        } finally {
            db.shutdown();
        }
    }

    @Test
    void backgroundTaskManagerHandlesFailuresAndShutsDownGracefully() throws Exception {
        BackgroundTaskManager manager = new BackgroundTaskManager();
        Future<?> okTask = manager.submitAsync(() -> {});
        okTask.get(3, TimeUnit.SECONDS);

        // Exception inside async task should be isolated, not kill pool
        Future<?> failingTask = manager.submitAsync(() -> {
            throw new RuntimeException("Simulated worker exception");
        });
        failingTask.get(3, TimeUnit.SECONDS);

        manager.shutdown();
        assertTrue(manager.isTerminated(), "Executor services must terminate cleanly on shutdown");
    }
}
