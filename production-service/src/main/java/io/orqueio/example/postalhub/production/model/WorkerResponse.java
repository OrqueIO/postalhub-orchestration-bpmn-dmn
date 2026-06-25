package io.orqueio.example.postalhub.production.model;

import com.fasterxml.jackson.annotation.JsonProperty;
import lombok.AllArgsConstructor;
import lombok.Data;
import lombok.NoArgsConstructor;

@Data
@NoArgsConstructor
@AllArgsConstructor
public class WorkerResponse {

    @JsonProperty("correlationId")
    private String correlationId;

    @JsonProperty("success")
    private boolean success;

    @JsonProperty("message")
    private String message;
}
