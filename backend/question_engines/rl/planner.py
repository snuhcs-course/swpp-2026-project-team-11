"""CPU counterpart of the training policy's five-way question lookahead."""
import torch

from question_engines.decision_tree.contracts import PERSONAL_ANSWER_IDS


def coherent_branches(raw, probability, current):
    """Match the response-weighted mean of each food's branches to its current score."""
    logits = torch.logit(raw.clamp(1e-6, 1.0 - 1e-6))
    lo, hi = torch.full_like(current, -40.0), torch.full_like(current, 40.0)
    for _ in range(18):
        mid = (lo + hi) * 0.5
        mean = (torch.sigmoid(logits + mid[:, None]) * probability[:, :, None]).sum(1)
        lo = torch.where(mean < current, mid, lo)
        hi = torch.where(mean >= current, mid, hi)
    result = torch.sigmoid(logits + ((lo + hi) * 0.5)[:, None])
    result = torch.where((current <= 0)[:, None], 0.0, result)
    return torch.where((current >= 1)[:, None], 1.0, result)


def question_gains(answers, feedback, prediction, predict):
    """Value each unasked question in the same reward units used to train PPO."""
    questions = (answers[0] == 0).nonzero().flatten()
    options = len(PERSONAL_ANSWER_IDS)
    indices = questions.repeat_interleave(options)
    labels = torch.arange(1, options + 1, device=answers.device).repeat(len(questions))
    branch_scores = []
    # Limit temporary tensors for the real catalogue, which can include campus menus.
    for q, a in zip(indices.split(32), labels.split(32)):
        histories = answers.expand(len(q), -1).clone()
        histories[torch.arange(len(q), device=q.device), q] = a
        branch_scores.append(predict(histories, feedback.expand(len(q), -1))["acceptance_probability"])
    current = prediction["acceptance_probability"]
    raw = torch.cat(branch_scores).reshape(len(questions), options, current.shape[1])
    probability = prediction["response_probability"][0, questions]
    corrected = coherent_branches(raw, probability, current.expand(len(questions), -1))
    improvement = (corrected.amax(-1) * probability).sum(-1) - current.amax(-1)
    gain = torch.full_like(answers, -0.05, dtype=current.dtype)
    gain[0, questions] = 2 * improvement.clamp_min(0.0) - 0.05
    return gain
