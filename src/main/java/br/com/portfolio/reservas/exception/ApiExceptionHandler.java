package br.com.portfolio.reservas.exception;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.TypeMismatchException;
import org.springframework.dao.DataAccessResourceFailureException;
import org.springframework.dao.TransientDataAccessException;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpStatus;
import org.springframework.http.HttpStatusCode;
import org.springframework.http.ProblemDetail;
import org.springframework.http.ResponseEntity;
import org.springframework.http.converter.HttpMessageNotReadableException;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.transaction.CannotCreateTransactionException;
import org.springframework.web.bind.MethodArgumentNotValidException;
import org.springframework.web.bind.MissingServletRequestParameterException;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.RestControllerAdvice;
import org.springframework.web.context.request.WebRequest;
import org.springframework.web.method.annotation.MethodArgumentTypeMismatchException;
import org.springframework.web.servlet.mvc.method.annotation.ResponseEntityExceptionHandler;

@RestControllerAdvice
public class ApiExceptionHandler extends ResponseEntityExceptionHandler {
    private static final Logger LOG = LoggerFactory.getLogger(ApiExceptionHandler.class);

    @ExceptionHandler({PeriodoInvalidoException.class, ObservacaoInvalidaException.class, SenhaInvalidaException.class})
    ProblemDetail entradaInvalida(RuntimeException erro) {
        return ProblemDetail.forStatusAndDetail(HttpStatus.BAD_REQUEST, erro.getMessage());
    }

    @ExceptionHandler(RecursoNaoEncontradoException.class)
    ProblemDetail recursoNaoEncontrado(RecursoNaoEncontradoException erro) {
        return ProblemDetail.forStatusAndDetail(HttpStatus.NOT_FOUND, erro.getMessage());
    }

    @ExceptionHandler(ConflitoReservaException.class)
    ProblemDetail conflitoReserva(ConflitoReservaException erro) {
        return ProblemDetail.forStatusAndDetail(HttpStatus.CONFLICT, erro.getMessage());
    }

    @ExceptionHandler(EmailEmUsoException.class)
    ProblemDetail emailEmUso(EmailEmUsoException erro) {
        return ProblemDetail.forStatusAndDetail(HttpStatus.CONFLICT, erro.getMessage());
    }

    @ExceptionHandler(AccessDeniedException.class)
    ProblemDetail acessoNegado(AccessDeniedException erro) {
        return ProblemDetail.forStatusAndDetail(HttpStatus.FORBIDDEN, "Acesso negado.");
    }

    @ExceptionHandler(AssistenteIndisponivelException.class)
    ProblemDetail assistenteIndisponivel(AssistenteIndisponivelException erro) {
        return ProblemDetail.forStatusAndDetail(HttpStatus.SERVICE_UNAVAILABLE, erro.getMessage());
    }

    @Override
    protected ResponseEntity<Object> handleMethodArgumentNotValid(MethodArgumentNotValidException erro,
            HttpHeaders headers, HttpStatusCode status, WebRequest request) {
        var problema = ProblemDetail.forStatusAndDetail(status, "Revise os campos informados.");
        var campos = erro.getBindingResult().getFieldErrors().stream()
                .map(campo -> new ErroCampo(campo.getField(),
                        campo.isBindingFailure() ? "Formato inválido." : campo.getDefaultMessage()))
                .toList();
        problema.setProperty("erros", campos);
        return handleExceptionInternal(erro, problema, headers, status, request);
    }

    @Override
    protected ResponseEntity<Object> handleHttpMessageNotReadable(HttpMessageNotReadableException erro,
            HttpHeaders headers, HttpStatusCode status, WebRequest request) {
        var problema = ProblemDetail.forStatusAndDetail(status, "Envie um corpo JSON válido com os campos esperados.");
        return handleExceptionInternal(erro, problema, headers, status, request);
    }

    @Override
    protected ResponseEntity<Object> handleTypeMismatch(TypeMismatchException erro,
            HttpHeaders headers, HttpStatusCode status, WebRequest request) {
        String detalhe = "Um parâmetro tem formato inválido.";
        if (erro instanceof MethodArgumentTypeMismatchException argumento) {
            detalhe = "O parâmetro '%s' tem formato inválido.".formatted(argumento.getName());
        }
        var problema = ProblemDetail.forStatusAndDetail(status, detalhe);
        return handleExceptionInternal(erro, problema, headers, status, request);
    }

    @Override
    protected ResponseEntity<Object> handleMissingServletRequestParameter(MissingServletRequestParameterException erro,
            HttpHeaders headers, HttpStatusCode status, WebRequest request) {
        String detalhe = "Informe o parâmetro '%s'.".formatted(erro.getParameterName());
        var problema = ProblemDetail.forStatusAndDetail(status, detalhe);
        return handleExceptionInternal(erro, problema, headers, status, request);
    }

    @ExceptionHandler({TransientDataAccessException.class, DataAccessResourceFailureException.class,
            CannotCreateTransactionException.class})
    ProblemDetail bancoIndisponivel(Exception erro) {
        LOG.warn("Falha temporária ao acessar o banco de dados.", erro);
        return ProblemDetail.forStatusAndDetail(HttpStatus.SERVICE_UNAVAILABLE,
                "Não foi possível acessar a agenda neste momento. Tente novamente em instantes.");
    }

    @ExceptionHandler(Exception.class)
    ProblemDetail erroInesperado(Exception erro) {
        LOG.error("Falha inesperada ao processar a requisição.", erro);
        return ProblemDetail.forStatusAndDetail(HttpStatus.INTERNAL_SERVER_ERROR,
                "Ocorreu um erro interno ao processar a requisição.");
    }

    private record ErroCampo(String campo, String mensagem) {}
}
