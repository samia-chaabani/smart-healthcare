package tn.health.dashboard.web;

import graphql.GraphQLError;
import graphql.GraphqlErrorBuilder;
import graphql.schema.DataFetchingEnvironment;
import org.springframework.graphql.execution.DataFetcherExceptionResolverAdapter;
import org.springframework.graphql.execution.ErrorType;
import org.springframework.stereotype.Component;
import org.springframework.web.server.ResponseStatusException;

@Component
public class DashboardGraphQlExceptionResolver extends DataFetcherExceptionResolverAdapter {

    @Override
    protected GraphQLError resolveToSingleError(Throwable exception, DataFetchingEnvironment environment) {
        if (exception instanceof ResponseStatusException statusException
                && statusException.getStatusCode().value() == 403) {
            return GraphqlErrorBuilder.newError(environment)
                    .message(statusException.getReason())
                    .errorType(ErrorType.FORBIDDEN)
                    .build();
        }
        return null;
    }
}
