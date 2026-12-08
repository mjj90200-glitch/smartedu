package com.smartedu.agent.runtime;

public record RuntimeEvent(long seq, String type, String payloadJson) {
}
