package tn.enicarthage.hopital.alertes.config;

import graphql.GraphQLError;
import graphql.GraphqlErrorBuilder;
import graphql.schema.DataFetchingEnvironment;
import java.util.Map;
import org.springframework.graphql.execution.DataFetcherExceptionResolverAdapter;
import org.springframework.graphql.execution.ErrorType;
import org.springframework.stereotype.Component;
import tn.enicarthage.hopital.alertes.domaine.MetierException;

@Component
public class TraductionErreurs extends DataFetcherExceptionResolverAdapter {
    private static final org.slf4j.Logger LOG = org.slf4j.LoggerFactory.getLogger(TraductionErreurs.class);

    @Override
    protected GraphQLError resolveToSingleError(Throwable ex, DataFetchingEnvironment env) {
        if (ex instanceof MetierException m) {
            LOG.warn("{} sur {} : {}", m.code, env.getField().getName(), m.getMessage());
            return GraphqlErrorBuilder.newError(env)
                    .errorType(switch (m.code) {
                        case "ACCES_REFUSE" -> ErrorType.FORBIDDEN;
                        case "NON_AUTHENTIFIE" -> ErrorType.UNAUTHORIZED;
                        default -> ErrorType.BAD_REQUEST;
                    })
                    .message(m.getMessage())
                    .extensions(Map.of("code", m.code))
                    .build();
        }
        return null;
    }
}
