package org.escola.rest;

import java.text.SimpleDateFormat;
import java.time.Instant;
import java.util.ArrayList;
import java.util.Date;
import java.util.List;

import javax.inject.Inject;
import javax.ws.rs.POST;
import javax.ws.rs.Path;
import javax.ws.rs.core.Response;

import org.escolar.model.ConversaWhatsAppRecente;
import org.escolar.service.ConversaWhatsAppRecenteService;

import br.com.aaf.base.whats.model.ContatoWati;
import br.com.aaf.base.whats.model.MensagemWhatsapp;
import br.com.aaf.base.whats.model.MensagensWatiUtilitario;

/**
 * Disparado pelo Gerenciador a cada 15min (não por requisição de usuário) pra
 * atualizar o cache de conversas recentes do WhatsApp (Favo) usado no
 * dashboard. A busca precisa rodar aqui (e não no Gerenciador/Raspberry Pi)
 * porque o Java antigo da Pi é bloqueado pelo Cloudflare da Wati (HTTP 403,
 * "error code: 1010" - bloqueio por assinatura TLS do cliente).
 */
@Path("/whatsapp")
public class WhatsAppCacheResource {

	@Inject
	private ConversaWhatsAppRecenteService conversaWhatsAppRecenteService;

	@POST
	@Path("/atualizarCache")
	public Response atualizarCache() {
		try {
			List<ConversaWhatsAppRecente> novas = buscarConversasAtivas();
			conversaWhatsAppRecenteService.substituirTodas(novas);
			return Response.ok("{\"ok\":true,\"total\":" + novas.size() + "}").build();
		} catch (Exception e) {
			e.printStackTrace();
			return Response.serverError().build();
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

			List<MensagemWhatsapp> msgs = util.getMensagens(c.getPhone());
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
			cr.setNaoLida(!ultima.isOwner());
			cr.setAtualizadoEm(new Date());
			resultado.add(cr);
		}
		return resultado;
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
