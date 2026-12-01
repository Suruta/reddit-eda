package com.reddit.notification.event;

import java.time.Instant;
import java.util.UUID;

import org.springframework.kafka.annotation.KafkaListener;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;

import com.reddit.notification.contact.UserContact;
import com.reddit.notification.contact.UserContactRepository;
import com.reddit.notification.mail.MailService;
import com.reddit.notification.mail.NotificationEmail;
import com.reddit.notification.notification.Notification;
import com.reddit.notification.notification.NotificationRepository;

import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;

/** Turns business events from other services into e-mails. */
@Slf4j
@Component
@RequiredArgsConstructor
public class NotificationConsumer {

    private final UserContactRepository contacts;
    private final NotificationRepository notifications;
    private final MailService mailService;

    @KafkaListener(topics = Topics.USER_REGISTERED, groupId = "notification-service",
            properties = "spring.json.value.default.type=com.reddit.notification.event.UserRegisteredEvent")
    @Transactional
    public void onUserRegistered(UserRegisteredEvent event) {
        contacts.save(new UserContact(event.userId(), event.username(), event.email()));

        deliver(event.eventId(), event.userId(), "ACTIVATION", new NotificationEmail(
                "Please activate your account", event.email(),
                "Thank you for signing up to Spring Reddit, "
                        + "please click on the below url to activate your account:\n" + event.activationLink()));
    }

    @KafkaListener(topics = Topics.COMMENT_CREATED, groupId = "notification-service",
            properties = "spring.json.value.default.type=com.reddit.notification.event.CommentCreatedEvent")
    @Transactional
    public void onCommentCreated(CommentCreatedEvent event) {
        if (event.postAuthorId() == null || event.postAuthorId().equals(event.commenterId())) {
            return; // nobody to notify, or the author commented on their own post
        }
        UserContact author = contacts.findById(event.postAuthorId()).orElse(null);
        if (author == null) {
            log.warn("No contact data for user {}, comment event {} skipped", event.postAuthorId(), event.eventId());
            return;
        }
        deliver(event.eventId(), author.getUserId(), "COMMENT", new NotificationEmail(
                event.commenterUsername() + " commented on your post", author.getEmail(),
                event.commenterUsername() + " posted a comment on your post \"" + event.postName() + "\"."));
    }

    private void deliver(UUID eventId, Long recipientUserId, String type, NotificationEmail email) {
        if (notifications.existsByEventId(eventId)) {
            log.info("Event {} already processed, skipping", eventId);
            return;
        }
        mailService.sendMail(email);
        notifications.save(Notification.builder()
                .eventId(eventId)
                .recipientUserId(recipientUserId)
                .type(type)
                .subject(email.getSubject())
                .status("SENT")
                .createdAt(Instant.now())
                .build());
    }
}
