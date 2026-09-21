package com.clinic.c46.clinical.workflow.application.command;

import java.util.List;

public record InitialRedisQueueCommand(List<String> departmentIds) {
}
