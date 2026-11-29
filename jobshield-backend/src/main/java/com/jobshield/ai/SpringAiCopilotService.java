package com.jobshield.ai;

import com.jobshield.ai.dto.CopilotRequest;
import com.jobshield.ai.dto.CopilotResponse;

public interface SpringAiCopilotService {

    CopilotResponse advise(CopilotRequest request);
}
