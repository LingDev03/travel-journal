package com.traveljournal.graphql;

import graphql.analysis.MaxQueryComplexityInstrumentation;
import graphql.analysis.MaxQueryDepthInstrumentation;
import graphql.execution.instrumentation.Instrumentation;
import java.util.List;
import org.springframework.boot.autoconfigure.graphql.GraphQlSourceBuilderCustomizer;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

@Configuration
public class GraphqlQueryLimits {
    @Bean
    GraphQlSourceBuilderCustomizer graphqlQueryLimitsCustomizer() {
        List<Instrumentation> limits = List.of(
                new MaxQueryDepthInstrumentation(8),
                new MaxQueryComplexityInstrumentation(500));
        return builder -> builder.instrumentation(limits);
    }
}
