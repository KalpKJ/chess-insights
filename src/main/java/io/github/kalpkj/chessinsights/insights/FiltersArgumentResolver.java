package io.github.kalpkj.chessinsights.insights;

import org.springframework.core.MethodParameter;
import org.springframework.web.bind.support.WebDataBinderFactory;
import org.springframework.web.context.request.NativeWebRequest;
import org.springframework.web.method.support.HandlerMethodArgumentResolver;
import org.springframework.web.method.support.ModelAndViewContainer;

/**
 * Lets a controller method simply take a {@link Filters} parameter: Spring
 * asks this class for it, and it reads ?time=, ?color=, ?from= and ?to= from
 * the address. Written once, for every filtered page.
 */
class FiltersArgumentResolver implements HandlerMethodArgumentResolver {

    @Override
    public boolean supportsParameter(MethodParameter parameter) {
        return parameter.getParameterType() == Filters.class;
    }

    @Override
    public Filters resolveArgument(MethodParameter parameter, ModelAndViewContainer mavContainer,
            NativeWebRequest request, WebDataBinderFactory binderFactory) {
        return Filters.parse(request.getParameter("time"), request.getParameter("color"),
                request.getParameter("from"), request.getParameter("to"));
    }
}
