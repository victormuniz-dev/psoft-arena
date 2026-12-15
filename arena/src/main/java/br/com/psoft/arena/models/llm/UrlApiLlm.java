package br.com.psoft.arena.models.llm;

import java.net.InetAddress;
import java.net.URI;
import java.net.URISyntaxException;
import java.net.UnknownHostException;
import java.util.Locale;

/** Validação sem DNS no cadastro. O cliente verifica também os IPs no momento do envio. */
public final class UrlApiLlm {
    private UrlApiLlm() {}

    public static URI validar(String valor) {
        try {
            URI uri = new URI(valor == null ? "" : valor.trim());
            if (!"https".equalsIgnoreCase(uri.getScheme()) || uri.getHost() == null
                    || uri.getRawUserInfo() != null || uri.getRawQuery() != null || uri.getRawFragment() != null
                    || uri.getPort() == 0 || uri.getPort() > 65535 || uri.getRawPath().contains("%")
                    || !uri.normalize().equals(uri)) {
                throw invalida();
            }
            String host = uri.getHost().toLowerCase(Locale.ROOT);
            if (host.endsWith(".")) {
                host = host.substring(0, host.length() - 1);
            }
            if (host.equals("localhost") || host.endsWith(".localhost")) {
                throw invalida();
            }
            if (host.startsWith("[") || host.matches("[0-9.]+")) {
                validarEndereco(InetAddress.getByName(host));
            }
            return uri;
        } catch (URISyntaxException | UnknownHostException e) {
            throw invalida();
        }
    }

    public static void validarEndereco(InetAddress ip) {
        byte[] bytes = ip.getAddress();
        boolean localIpv6 = bytes.length == 16 && (bytes[0] & 0xfe) == 0xfc;
        if (ip.isAnyLocalAddress() || ip.isLoopbackAddress() || ip.isSiteLocalAddress()
                || ip.isLinkLocalAddress() || ip.isMulticastAddress() || localIpv6) {
            throw invalida();
        }
    }

    public static boolean mesmoDestino(String anterior, String nova) {
        URI b = validar(nova);
        URI a;
        try {
            a = validar(anterior);
        } catch (IllegalArgumentException e) {
            return false; // A correção de um destino legado inseguro também exige rotação.
        }
        return a.getHost().equalsIgnoreCase(b.getHost())
                && portaHttps(a) == portaHttps(b)
                && a.getPath().replaceFirst("/$", "").equals(b.getPath().replaceFirst("/$", ""));
    }

    private static int portaHttps(URI uri) {
        return uri.getPort() == -1 ? 443 : uri.getPort();
    }

    public static void validarCamposPublicos(String nome, String url, String chave) {
        validar(url);
        if (chave != null && !chave.isBlank() && (nome.contains(chave) || url.contains(chave))) {
            throw new IllegalArgumentException("Os campos públicos não podem conter a chave da API");
        }
    }

    public static String paraConsulta(String valor) {
        try {
            return validar(valor).toString();
        } catch (IllegalArgumentException e) {
            return null; // Configuração legada insegura: nunca ecoar a URL enviada.
        }
    }

    private static IllegalArgumentException invalida() {
        return new IllegalArgumentException("URL de LLM inválida: informe um destino HTTPS público sem credenciais");
    }
}
