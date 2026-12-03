package service;

import java.util.List;

/**
 * Helper record which carries a finished database operation's value, plus any warnings (i.e. from failed writes)
 */
public record Result<T>(T value, List<String> warnings) {}
