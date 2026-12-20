package com.hypecut.account;

import java.util.UUID;

/**
 * An account is about to be deleted. Features that keep something outside the database (files, connections to other
 * services, open chats) remove it now; the rows go with the account. Throwing stops the deletion.
 */
public record AccountDeletingEvent(UUID accountId) {
}
