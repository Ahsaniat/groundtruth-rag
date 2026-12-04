package dev.softwarefarm.groundtruth.answer;

import dev.softwarefarm.groundtruth.model.Models.AnswerSentence;

import java.util.List;

public record AnswerDraft(String answer, List<AnswerSentence> sentences, String strategy) {}
