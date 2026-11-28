package com.example.enterprise.comum.erro;

import jakarta.servlet.http.HttpServletRequest;
import jakarta.validation.ConstraintViolationException;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.http.HttpStatus;
import org.springframework.http.ProblemDetail;
import org.springframework.http.converter.HttpMessageNotReadableException;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.validation.FieldError;
import org.springframework.web.bind.MethodArgumentNotValidException;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.RestControllerAdvice;
import org.springframework.web.method.annotation.MethodArgumentTypeMismatchException;
import org.springframework.web.servlet.resource.NoResourceFoundException;

import java.net.URI;
import java.util.ArrayList;
import java.util.List;

/**
 * Padroniza todas as respostas de erro da API no formato ProblemDetail (RFC 7807).
 */
@RestControllerAdvice
public class GlobalExceptionHandler {

    private static final Logger LOG = LoggerFactory.getLogger(GlobalExceptionHandler.class);
    private static final String BASE_ERROS = "https://api.exemplo.com/erros/";

    @ExceptionHandler(RecursoNaoEncontradoException.class)
    public ProblemDetail tratarNaoEncontrado(RecursoNaoEncontradoException excecao, HttpServletRequest requisicao) {
        ProblemDetail problema = criarProblema(HttpStatus.NOT_FOUND, "Recurso não encontrado", excecao.getMessage(), requisicao);
        problema.setType(URI.create(BASE_ERROS + "recurso-nao-encontrado"));
        return problema;
    }

    @ExceptionHandler(RegraDeNegocioException.class)
    public ProblemDetail tratarRegraDeNegocio(RegraDeNegocioException excecao, HttpServletRequest requisicao) {
        ProblemDetail problema = criarProblema(HttpStatus.UNPROCESSABLE_ENTITY, "Regra de negócio violada", excecao.getMessage(), requisicao);
        problema.setType(URI.create(BASE_ERROS + "regra-de-negocio"));
        return problema;
    }

    @ExceptionHandler(ParametroInvalidoException.class)
    public ProblemDetail tratarParametroInvalido(ParametroInvalidoException excecao, HttpServletRequest requisicao) {
        ProblemDetail problema = criarProblema(HttpStatus.BAD_REQUEST, "Parâmetro inválido", excecao.getMessage(), requisicao);
        problema.setType(URI.create(BASE_ERROS + "parametro-invalido"));
        return problema;
    }

    @ExceptionHandler(CredenciaisInvalidasException.class)
    public ProblemDetail tratarCredenciaisInvalidas(CredenciaisInvalidasException excecao, HttpServletRequest requisicao) {
        ProblemDetail problema = criarProblema(HttpStatus.UNAUTHORIZED, "Não autenticado", excecao.getMessage(), requisicao);
        problema.setType(URI.create(BASE_ERROS + "credenciais-invalidas"));
        return problema;
    }

    @ExceptionHandler(TokenInvalidoException.class)
    public ProblemDetail tratarTokenInvalido(TokenInvalidoException excecao, HttpServletRequest requisicao) {
        ProblemDetail problema = criarProblema(HttpStatus.UNAUTHORIZED, "Não autenticado", excecao.getMessage(), requisicao);
        problema.setType(URI.create(BASE_ERROS + "token-invalido"));
        return problema;
    }

    @ExceptionHandler(MethodArgumentNotValidException.class)
    public ProblemDetail tratarValidacao(MethodArgumentNotValidException excecao, HttpServletRequest requisicao) {
        // Monta a lista de campos inválidos sem expor detalhes internos da aplicação.
        List<ErroCampo> erros = new ArrayList<>();
        for (FieldError erro : excecao.getBindingResult().getFieldErrors()) {
            erros.add(new ErroCampo(erro.getField(), erro.getDefaultMessage()));
        }
        ProblemDetail problema = criarProblema(HttpStatus.BAD_REQUEST, "Requisição inválida", "Um ou mais campos estão inválidos.", requisicao);
        problema.setType(URI.create(BASE_ERROS + "validacao"));
        problema.setProperty("erros", erros);
        return problema;
    }

    @ExceptionHandler(ConstraintViolationException.class)
    public ProblemDetail tratarConstraint(ConstraintViolationException excecao, HttpServletRequest requisicao) {
        // Converte cada violação de parâmetro em um item de erro legível.
        List<ErroCampo> erros = new ArrayList<>();
        excecao.getConstraintViolations().forEach(violacao ->
                erros.add(new ErroCampo(violacao.getPropertyPath().toString(), violacao.getMessage())));
        ProblemDetail problema = criarProblema(HttpStatus.BAD_REQUEST, "Requisição inválida", "Um ou mais parâmetros estão inválidos.", requisicao);
        problema.setType(URI.create(BASE_ERROS + "validacao"));
        problema.setProperty("erros", erros);
        return problema;
    }

    @ExceptionHandler(MethodArgumentTypeMismatchException.class)
    public ProblemDetail tratarTipoInvalido(MethodArgumentTypeMismatchException excecao, HttpServletRequest requisicao) {
        ProblemDetail problema = criarProblema(
                HttpStatus.BAD_REQUEST,
                "Parâmetro inválido",
                "O parâmetro '" + excecao.getName() + "' possui um valor inválido.",
                requisicao
        );
        problema.setType(URI.create(BASE_ERROS + "parametro-invalido"));
        return problema;
    }

    @ExceptionHandler(HttpMessageNotReadableException.class)
    public ProblemDetail tratarCorpoIlegivel(HttpMessageNotReadableException excecao, HttpServletRequest requisicao) {
        ProblemDetail problema = criarProblema(HttpStatus.BAD_REQUEST, "Requisição inválida", "O corpo da requisicao não pôde ser lido.", requisicao);
        problema.setType(URI.create(BASE_ERROS + "corpo-invalido"));
        return problema;
    }

    @ExceptionHandler(DataIntegrityViolationException.class)
    public ProblemDetail tratarConflito(DataIntegrityViolationException excecao, HttpServletRequest requisicao) {
        // Não expõe nomes de constraints nem SQL, apenas o conflito genérico.
        ProblemDetail problema = criarProblema(HttpStatus.CONFLICT, "Conflito de dados", "A operação viola uma restrição de unicidade ou integridade.", requisicao);
        problema.setType(URI.create(BASE_ERROS + "conflito"));
        return problema;
    }

    @ExceptionHandler(AccessDeniedException.class)
    public ProblemDetail tratarAcessoNegado(AccessDeniedException excecao, HttpServletRequest requisicao) {
        ProblemDetail problema = criarProblema(HttpStatus.FORBIDDEN, "Acesso negado", "Você não tem permissão para acessar este recurso.", requisicao);
        problema.setType(URI.create(BASE_ERROS + "acesso-negado"));
        return problema;
    }

    @ExceptionHandler(NoResourceFoundException.class)
    public ProblemDetail tratarRotaInexistente(NoResourceFoundException excecao, HttpServletRequest requisicao) {
        ProblemDetail problema = criarProblema(HttpStatus.NOT_FOUND, "Recurso não encontrado", "A rota solicitada não existe.", requisicao);
        problema.setType(URI.create(BASE_ERROS + "rota-nao-encontrada"));
        return problema;
    }

    @ExceptionHandler(Exception.class)
    public ProblemDetail tratarErroInesperado(Exception excecao, HttpServletRequest requisicao) {
        // Registra o erro completo no log, mas devolve apenas uma mensagem segura ao cliente.
        LOG.error("Erro inesperado ao processar a requisicao {}", requisicao.getRequestURI(), excecao);
        ProblemDetail problema = criarProblema(HttpStatus.INTERNAL_SERVER_ERROR, "Erro interno", "Ocorreu um erro inesperado. Tente novamente mais tarde.", requisicao);
        problema.setType(URI.create(BASE_ERROS + "erro-interno"));
        return problema;
    }

    private ProblemDetail criarProblema(HttpStatus status, String titulo, String detalhe, HttpServletRequest requisicao) {
        ProblemDetail problema = ProblemDetail.forStatusAndDetail(status, detalhe);
        problema.setTitle(titulo);
        problema.setInstance(URI.create(requisicao.getRequestURI()));
        return problema;
    }
}
