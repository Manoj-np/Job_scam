package com.jobshield.ai;

import com.jobshield.ai.dto.EvaluateRequest;
import com.jobshield.ai.dto.EvaluateResponse;

public interface AiEvaluationService {

    EvaluateResponse evaluate(EvaluateRequest request);
}
