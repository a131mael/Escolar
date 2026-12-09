package org.escola.rotina;

import java.io.BufferedReader;
import java.io.InputStreamReader;
import java.net.HttpURLConnection;
import java.net.URL;
import java.nio.charset.StandardCharsets;
import java.text.SimpleDateFormat;
import java.time.Instant;
import java.util.ArrayList;
import java.util.Collections;
import java.util.Comparator;
import java.util.Date;
import java.util.List;

import javax.annotation.PostConstruct;
import javax.ejb.Schedule;
import javax.ejb.Singleton;
import javax.ejb.Startup;
import javax.ejb.TransactionAttribute;
import javax.ejb.TransactionAttributeType;
import javax.inject.Inject;

import org.escolar.model.ConversaWhatsAppRecente;
import org.escolar.service.ConversaWhatsAppRecenteService;

import com.fasterxml.jackson.databind.ObjectMapper;

import br.com.aaf.base.base.Constantes;
import br.com.aaf.base.whats.model.ContatoWati;
import br.com.aaf.base.whats.model.MensagemWhatsapp;
import br.com.aaf.base.whats.model.MensagensWatiUtilitario;
import br.com.aaf.base.whats.model.RetornoMensagemWhatsappWati;

/**
 * Rotina automática que mantém o cache de conversas recentes do WhatsApp
 * (Favo) usado no dashboard. Rodava antes disparada pelo Gerenciador (Raspberry
 * Pi) a cada 15min, mas o Java antigo da Pi (8u65) é bloqueado pelo Cloudflare
 * da Wati (HTTP 403 "error code: 1010" - bloqueio por assinatura TLS do
 * cliente), então a rotina passou a viver direto aqui no Escolar.
 */
@Singleton
@Startup
public class AtualizadorConversasWhatsAppFavo {

	@Inject
	private ConversaWhatsAppRecenteService conversaWhatsAppRecenteService;

	@PostConstruct
	public void init() {
		System.out.println("ATUALIZADOR DE CONVERSAS WHATSAPP (FAVO) SUBIU");
	}

	@Schedule(minute = "*/15", hour = "*", persistent = false)
	@TransactionAttribute(TransactionAttributeType.NOT_SUPPORTED)
	public void atualizar() {
		System.out.println("Atualizando cache de conversas recentes do WhatsApp (Favo)......");
		try {
			List<ConversaWhatsAppRecente> novas = buscarConversasAtivas();
			conversaWhatsAppRecenteService.substituirTodas(novas);
			System.out.println("Cache de conversas do WhatsApp (Favo) atualizado: " + novas.size() + " conversas ativas.");
		} catch (Exception e) {
			e.printStackTrace();
		}
	}

	private List<ConversaWhatsAppRecente> buscarConversasAtivas() {
		List<ConversaWhatsAppRecente> resultado = new ArrayList<ConversaWhatsAppRecente>();
		MensagensWatiUtilitario util = new MensagensWatiUtilitario();
		List<ContatoWati> contatos = util.getContatosRecentes(120);

		long limiteInativo = System.currentTimeMillis() - (24L * 60 * 60 * 1000);

		int contador = 0;
		for (ContatoWati c : contatos) {
			if (c.getPhone() == null || c.getPhone().trim().isEmpty() || c.getPhone().toLowerCase().contains("x")) {
				continue;
			}

			long momentoAtividade = parseIso(c.getLastUpdated());
			if (momentoAtividade > 0 && momentoAtividade < limiteInativo) {
				continue;
			}

			List<MensagemWhatsapp> msgs = buscarMensagens(c.getPhone());
			contador++;
			// a Wati limita 10 requisicoes a cada 10s - fica 1 de folga (9) e espera
			// a janela toda passar antes de continuar
			if (contador % 9 == 0) {
				try {
					Thread.sleep(10500);
				} catch (InterruptedException ignored) {
				}
			}
			if (msgs == null || msgs.isEmpty()) {
				continue;
			}

			MensagemWhatsapp ultima = null;
			for (int i = msgs.size() - 1; i >= 0; i--) {
				if (!msgs.get(i).isTicket()) {
					ultima = msgs.get(i);
					break;
				}
			}
			if (ultima == null) {
				continue;
			}

			long momentoMensagem = momentoDaMensagem(ultima);
			if (momentoMensagem > 0 && momentoMensagem < limiteInativo) {
				continue;
			}

			ConversaWhatsAppRecente cr = new ConversaWhatsAppRecente();
			cr.setTelefone(c.getPhone());
			cr.setNomeContato(c.getFullName());
			cr.setTexto(ultima.isMidia()
					? ("[" + (ultima.isImagem() ? "imagem" : ultima.isAudio() ? "áudio" : ultima.isVideo() ? "vídeo" : "documento") + "]")
					: ultima.getText());
			cr.setMomento(momentoMensagem > 0 ? new Date(momentoMensagem) : new Date());
			// mensagem automática/template (ex: cobrança, aviso de protesto) sempre foi
			// enviada por nós, mas a Wati devolve "owner": null nesse eventType - o
			// Jackson transforma null em false (campo primitivo), fazendo parecer que
			// foi a pessoa que mandou quando na verdade fomos nós
			boolean enviadoPorNos = ultima.isOwner() || "broadcastMessage".equalsIgnoreCase(ultima.getEventType());
			cr.setNaoLida(!enviadoPorNos);
			cr.setAtualizadoEm(new Date());
			resultado.add(cr);
		}
		return resultado;
	}

	/**
	 * Busca as mensagens usando o telefone EXATAMENTE como a Wati devolveu no
	 * contato (sem passar pelo MensagensWatiUtilitario.getMensagens, que
	 * normaliza o telefone assumindo que é um número "cru" do nosso sistema -
	 * alguns contatos da Wati vêm com 12 dígitos, sem o "9" do celular, e essa
	 * normalização inseria/duplicava dígitos errado, fazendo a Wati responder
	 * "Contact not found" pra eles mesmo sendo o número certo).
	 */
	private List<MensagemWhatsapp> buscarMensagens(String telefoneWati) {
		HttpURLConnection conn = null;
		try {
			String numero = telefoneWati.replaceAll("[^0-9]", "");
			String url = Constantes.URL + Constantes.getMensagensPorNumero + numero;
			conn = (HttpURLConnection) new URL(url).openConnection();
			conn.setRequestMethod("GET");
			conn.setRequestProperty("Authorization", Constantes.TOKEN);
			conn.setConnectTimeout(10000);
			conn.setReadTimeout(15000);
			if (conn.getResponseCode() != 200) {
				return null;
			}
			StringBuilder sb = new StringBuilder();
			try (BufferedReader reader = new BufferedReader(new InputStreamReader(conn.getInputStream(), StandardCharsets.UTF_8))) {
				String linha;
				while ((linha = reader.readLine()) != null) {
					sb.append(linha);
				}
			}
			ObjectMapper mapper = new ObjectMapper();
			// a Wati devolve "messages" como um objeto único, não uma lista -
			// sem isso o Jackson não consegue encaixar no List<...> do DTO
			mapper.enable(com.fasterxml.jackson.databind.DeserializationFeature.ACCEPT_SINGLE_VALUE_AS_ARRAY);
			RetornoMensagemWhatsappWati retorno = mapper.readValue(sb.toString(), RetornoMensagemWhatsappWati.class);
			if (!"success".equalsIgnoreCase(retorno.getResult()) || retorno.getMessages() == null || retorno.getMessages().isEmpty()) {
				return null;
			}
			List<MensagemWhatsapp> mensagens = new ArrayList<MensagemWhatsapp>(
					java.util.Arrays.asList(retorno.getMessages().get(0).getItems()));
			Collections.sort(mensagens, Comparator.comparing(MensagemWhatsapp::getCreated));
			return mensagens;
		} catch (Exception e) {
			e.printStackTrace();
			return null;
		} finally {
			if (conn != null) {
				conn.disconnect();
			}
		}
	}

	private long parseIso(String iso) {
		try {
			if (iso == null) {
				return 0;
			}
			return Instant.parse(iso).toEpochMilli();
		} catch (Exception e) {
			return 0;
		}
	}

	private long momentoDaMensagem(MensagemWhatsapp msg) {
		try {
			long ts = Long.parseLong(msg.getTimestamp());
			if (ts > 0) {
				return ts * 1000L;
			}
		} catch (Exception ignored) {
		}
		try {
			if (msg.getCreated() != null) {
				return new SimpleDateFormat("yyyy-MM-dd'T'HH:mm:ss").parse(msg.getCreated().substring(0, 19)).getTime();
			}
		} catch (Exception ignored) {
		}
		return 0L;
	}
}
