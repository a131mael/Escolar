/*

n * JBoss, Home of Professional Open Source
 * Copyright 2013, Red Hat, Inc. and/or its affiliates, and individual
 * contributors by the @authors tag. See the copyright.txt in the
 * distribution for a full listing of individual contributors.
 *
 * Licensed under the Apache License, Version 2.0 (the "License");
 * you may not use this file except in compliance with the License.
 * You may obtain a copy of the License at
 * http://www.apache.org/licenses/LICENSE-2.0
 * Unless required by applicable law or agreed to in writing, software
 * distributed under the License is distributed on an "AS IS" BASIS,
 * WITHOUT WARRANTIES OR CONDITIONS OF ANY KIND, either express or implied.
 * See the License for the specific language governing permissions and
 * limitations under the License.
 */
package org.escola.controller.aluno;

import java.io.ByteArrayInputStream;
import java.io.File;
import java.io.FileInputStream;
import java.io.FileNotFoundException;
import java.io.FileOutputStream;
import java.io.IOException;
import java.io.InputStream;
import java.io.Serializable;
import java.io.UnsupportedEncodingException;
import java.math.BigDecimal;
import java.security.KeyManagementException;
import java.security.KeyStoreException;
import java.security.NoSuchAlgorithmException;
import java.security.cert.CertificateException;
import java.security.cert.X509Certificate;
import java.text.DateFormat;
import java.text.ParseException;
import java.util.ArrayList;
import java.util.Calendar;
import java.util.Date;
import java.util.HashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;

import javax.annotation.PostConstruct;
import javax.enterprise.inject.Produces;
import javax.faces.application.FacesMessage;
import javax.faces.context.FacesContext;
import javax.faces.view.ViewScoped;
import javax.inject.Inject;
import javax.inject.Named;
import javax.net.ssl.HttpsURLConnection;
import javax.net.ssl.SSLContext;
import javax.net.ssl.TrustManager;
import javax.net.ssl.X509TrustManager;
import javax.xml.bind.JAXBContext;
import javax.xml.bind.Marshaller;

import org.aaf.escolar.enums.BairroEnum;
import org.aaf.escolar.enums.EscolaEnum;
import org.aaf.escolar.nfs.ItemNFS;
import org.aaf.escolar.nfs.ListaItensNFS;
import org.aaf.escolar.nfs.NF;
import org.aaf.escolar.nfs.NFSeDTO;
import org.aaf.escolar.nfs.PrestadorNFS;
import org.aaf.escolar.nfs.TomadorNFS;
import org.aaf.financeiro.model.Boleto;
import org.aaf.financeiro.model.Pagador;
import org.aaf.financeiro.sicoob.util.CNAB240_REMESSA_SICOOB;
import org.aaf.financeiro.sicoob.util.CNAB240_RETORNO_SICOOB;
import org.aaf.financeiro.sicoob.util.CNAB240_SICOOB;
import org.aaf.financeiro.util.ImportadorArquivo;
import org.aaf.financeiro.util.OfficeUtil;
import org.aaf.financeiro.util.constantes.Constante;
import org.apache.http.HttpEntity;
import org.apache.http.HttpResponse;
import org.apache.http.client.ClientProtocolException;
import org.apache.http.client.methods.HttpPost;
import org.apache.http.config.Registry;
import org.apache.http.config.RegistryBuilder;
import org.apache.http.conn.socket.ConnectionSocketFactory;
import org.apache.http.conn.socket.PlainConnectionSocketFactory;
import org.apache.http.conn.ssl.NoopHostnameVerifier;
import org.apache.http.conn.ssl.SSLConnectionSocketFactory;
import org.apache.http.entity.mime.MultipartEntityBuilder;
import org.apache.http.entity.mime.content.FileBody;
import org.apache.http.impl.client.CloseableHttpClient;
import org.apache.http.impl.client.HttpClients;
import org.apache.http.impl.conn.BasicHttpClientConnectionManager;
import org.apache.http.ssl.SSLContexts;
import org.apache.http.ssl.TrustStrategy;
import org.apache.http.util.EntityUtils;
import org.apache.shiro.SecurityUtils;
import org.escola.util.Contants;
import org.escola.util.FileDownload;
import org.escola.validator.CPFValidator;
import org.escolar.controller.OfficeDOCUtil;
import org.escolar.controller.OfficePDFUtil;
import org.escolar.enums.BimestreEnum;
import org.escolar.enums.CanalMensagem;
import org.escolar.enums.DisciplinaEnum;
import org.escolar.enums.PerioddoEnum;
import org.escolar.enums.Serie;
import org.escolar.enums.StatusBoletoEnum;
import org.escolar.enums.StatusContratoEnum;
import org.escolar.enums.TipoMembro;
import org.escolar.enums.TipoMensagem;
import org.escolar.model.Aluno;
import org.escolar.model.AlunoAvaliacao;
import org.escolar.model.Configuracao;
import org.escolar.model.ContratoAluno;
import org.escolar.model.Custo;
import org.escolar.model.Member;
import org.escolar.model.MensagemAluno;
import org.escolar.model.PromessaPagamentoBoleto;
import org.escolar.model.SuspensaoContrato;
import org.escolar.rotinasAutomaticas.EnviadorEmail;
import org.escolar.service.AlunoService;
import org.escolar.service.AvaliacaoService;
import org.escolar.service.ConfiguracaoService;
import org.escolar.service.DevedorService;
import org.escolar.service.FinanceiroService;
import org.escolar.service.MensagemAlunoService;
import org.escolar.service.PromessaPagamentoService;
import org.escolar.service.SuspensaoContratoService;
import org.escolar.service.TabelaPrecoService;
import org.escolar.service.TurmaService;
import org.escolar.util.CompactadorZip;
import org.escolar.util.CurrencyWriter;
import org.escolar.util.FileUtils;
import org.escolar.util.Formatador;
import org.escolar.util.ImpressoesUtils;
import org.escolar.util.Util;
import org.escolar.util.Verificador;
import org.primefaces.event.SelectEvent;
import org.primefaces.event.UnselectEvent;
import org.primefaces.model.LazyDataModel;
import org.primefaces.model.SortOrder;
import org.primefaces.model.StreamedContent;

import br.com.aaf.base.base.EnviadorWhats;
import br.com.aaf.base.whats.model.MensagemWhatsapp;
import br.com.aaf.base.whats.model.MensagensWatiUtilitario;
import br.com.aaf.base.whats.model.Parametro;

@Named
@ViewScoped
public class AlunoController implements Serializable {

	/****/
	private static final long serialVersionUID = 1L;

	@Produces
	@Named
	private Aluno aluno;

	@Produces
	@Named
	private Boleto boleto;

	private boolean irmao1;

	private boolean irmao2;

	private boolean irmao3;

	private boolean irmao4;
	
	private String codIrmao;

	@Produces
	@Named
	private List<Aluno> alunos;

	private String ultimoErroEnvioNFS;

	@Inject
	private AlunoService alunoService;

	@Inject
	private org.escolar.service.MemberRegistration memberRegistration;

	@Inject
	private SuspensaoContratoService suspensaoContratoService;

	@Inject
	private PromessaPagamentoService promessaPagamentoService;

	@Inject
	private DevedorService devedorService;

	@Inject
	private TabelaPrecoService tabelaPrecoService;

	@Inject
	private FinanceiroService financeiroService;

	@Inject
	private org.escolar.service.SicoobBoletoService sicoobBoletoService;

	@Inject
	private org.escolar.service.NFSeNacionalService nfseNacionalService;

	@Inject
	private org.escolar.service.NotaFiscalService notaFiscalService;

	@Inject
	private ConfiguracaoService configuracaoService;

	@Inject
	private AvaliacaoService avaliacaoService;
	
	@Inject
	private MensagemAlunoService mensagemAlunoService;


	@Inject
	private TurmaService carroService;

	private OfficeDOCUtil officeDOCUtil;
	CurrencyWriter cw;

	@Named
	private BimestreEnum bimestreSel;
	@Named
	private DisciplinaEnum disciplinaSel;

	private LazyDataModel<Aluno> lazyListDataModel;

	private LazyDataModel<Aluno> lazyListDataModelRoot;

	private LazyDataModel<Aluno> lazyListDataModelCanceladas;

	private LazyDataModel<Boleto> lazyListDataModelBoletos;

	private LazyDataModel<Aluno> lazyListDataModelExAlunos;

	private LazyDataModel<Aluno> lazyListDataModelUltimoAnoLetivo;

	private PromessaPagamentoBoleto promessaNova;

	private Configuracao configuracao;
	
	private List<MensagemWhatsapp> mensagens = new ArrayList<>();

	private Aluno alunoConversa;
	private String telefoneConversaAtual;

	private boolean atual = true;

	private long total = 0;
	private Double valorTotal = 0D;

	@PostConstruct
	private void init() {
		if (aluno == null) {
			Object obj = Util.getAtributoSessao("aluno");
			if (obj != null) {
				aluno = (Aluno) obj;
				if (aluno.getIrmao1() != null
						&& (aluno.getIrmao1().getRemovido() == null || !aluno.getIrmao1().getRemovido())) {
					irmao1 = true;
				}
				if (aluno.getIrmao2() != null
						&& (aluno.getIrmao2().getRemovido() == null || !aluno.getIrmao2().getRemovido())) {
					irmao2 = true;
				}
				if (aluno.getIrmao3() != null
						&& (aluno.getIrmao3().getRemovido() == null || !aluno.getIrmao3().getRemovido())) {
					irmao3 = true;
				}
				if (aluno.getIrmao4() != null
						&& (aluno.getIrmao4().getRemovido() == null || !aluno.getIrmao4().getRemovido())) {
					irmao4 = true;
				}

			} else {
				aluno = new Aluno();
				aluno.setCodigo(alunoService.getProximoCodigo() + "");
			}
		}

		officeDOCUtil = new OfficeDOCUtil();
		cw = new CurrencyWriter();
		configuracao = configuracaoService.getConfiguracao();
		setPromessaNova(new PromessaPagamentoBoleto());
	}
	
	
	public LazyDataModel<Aluno> getLazyDataModelCanceladas() {
		if (lazyListDataModelCanceladas == null) {

			lazyListDataModelCanceladas = new LazyDataModel<Aluno>() {

				@Override
				public Aluno getRowData(String rowKey) {
					return alunoService.findById(Long.valueOf(rowKey));
				}

				@Override
				public Object getRowKey(Aluno al) {
					return al.getId();
				}

				@Override
				public List<Aluno> load(int first, int pageSize, String order, SortOrder so,
						Map<String, Object> where) {

					Map<String, Object> filtros = new HashMap<String, Object>();

					filtros.put("anoLetivo", configuracao.getAnoLetivo());

					filtros.putAll(where);
					filtros.put("removido", true);

					if (filtros.containsKey("nomeAluno")) {
						filtros.put("nomeAluno", ((String) filtros.get("nomeAluno")).toUpperCase());
					}

					if (filtros.containsKey("periodo")) {
						filtros.put("periodo", filtros.get("periodo").equals("MANHA") ? PerioddoEnum.MANHA
								: filtros.get("periodo").equals("TARDE") ? PerioddoEnum.TARDE : PerioddoEnum.INTEGRAL);
					}

					if (filtros.containsKey("carroLevaParaEscola")) {
						String carro = filtros.get("carroLevaParaEscola").toString();
						filtros.put("carroLevaParaEscola", carroService.findByName(carro));
					}

					if (filtros.containsKey("carroPegaEscola")) {
						String carro = filtros.get("carroPegaEscola").toString();
						filtros.put("carroPegaEscola", carroService.findByName(carro));
					}


					if (filtros.containsKey("escola")) {
					    String escolaSelecionada = filtros.get("escola").toString();
					    
					    EscolaEnum escolaEnum = EscolaEnum.valueOf(escolaSelecionada);
					    filtros.put("escola", escolaEnum);
					    
					    if (escolaEnum != null) {
					        filtros.put("escola", escolaEnum);
					    } else {
					        filtros.remove("escola"); // opcional
					    }
					}
					
					if (filtros.containsKey("serie")) {
						if (filtros.get("serie").equals(Serie.JARDIM_I.toString())) {
							filtros.put("serie", Serie.JARDIM_I);
						} else if (filtros.get("serie").equals(Serie.JARDIM_II.toString())) {
							filtros.put("serie", Serie.JARDIM_II);
						} else if (filtros.get("serie").equals(Serie.MATERNAL.toString())) {
							filtros.put("serie", Serie.MATERNAL);
						} else if (filtros.get("serie").equals(Serie.PRE.toString())) {
							filtros.put("serie", Serie.PRE);
						} else if (filtros.get("serie").equals(Serie.PRIMEIRO_ANO.toString())) {
							filtros.put("serie", Serie.PRIMEIRO_ANO);
						} else if (filtros.get("serie").equals(Serie.SEGUNDO_ANO.toString())) {
							filtros.put("serie", Serie.SEGUNDO_ANO);
						} else if (filtros.get("serie").equals(Serie.TERCEIRO_ANO.toString())) {
							filtros.put("serie", Serie.TERCEIRO_ANO);
						} else if (filtros.get("serie").equals(Serie.QUARTO_ANO.toString())) {
							filtros.put("serie", Serie.QUARTO_ANO);
						} else if (filtros.get("serie").equals(Serie.QUINTO_ANO.toString())) {
							filtros.put("serie", Serie.QUINTO_ANO);
						}

					}

					String orderByParam = (order != null) ? order : "id";
					String orderParam = ("ASCENDING".equals(so.name())) ? "asc" : "desc";

					List<Aluno> ol = alunoService.find(first, pageSize, orderByParam, orderParam, filtros);
					valorTotal = sumAll(ol);
					if (ol != null && ol.size() > 0) {
						long count = alunoService.count(filtros);
						lazyListDataModelCanceladas.setRowCount((int) count);
						total = count;

						// FacesContext.getCurrentInstance().getPartialViewContext().getRenderIds().add("tbl:total");
						// RequestContext.getCurrentInstance().update("tbl:total");

						return ol;
					}
					long count = alunoService.count(filtros);
					total = count;
					// FacesContext.getCurrentInstance().getPartialViewContext().getRenderIds().add("tbl:total");
					// RequestContext.getCurrentInstance().update("tbl:total");
					this.setRowCount((int) count);
					return null;

				}
			};
			long count = alunoService.count(null);
			total = count;
			// FacesContext.getCurrentInstance().getPartialViewContext().getRenderIds().add("tbl:total");
			// RequestContext.getCurrentInstance().update("tbl:total");
			lazyListDataModelCanceladas.setRowCount((int) count);

		}

		return lazyListDataModelCanceladas;

	}

	public LazyDataModel<Aluno> getLazyDataModel() {
		if (lazyListDataModel == null) {

			lazyListDataModel = new LazyDataModel<Aluno>() {

				@Override
				public Aluno getRowData(String rowKey) {
					return alunoService.findById(Long.valueOf(rowKey));
				}

				@Override
				public Object getRowKey(Aluno al) {
					return al.getId();
				}

				@Override
				public List<Aluno> load(int first, int pageSize, String order, SortOrder so,
						Map<String, Object> where) {

					Map<String, Object> filtros = new HashMap<String, Object>();

					filtros.put("anoLetivo", configuracao.getAnoLetivo());

					filtros.putAll(where);
					if (filtros.containsKey("nomeAluno")) {
						filtros.put("nomeAluno", ((String) filtros.get("nomeAluno")).toUpperCase());
					}

					filtros.put("removido", false);
					if (filtros.containsKey("periodo")) {
						filtros.put("periodo", filtros.get("periodo").equals("MANHA") ? PerioddoEnum.MANHA
								: filtros.get("periodo").equals("TARDE") ? PerioddoEnum.TARDE : PerioddoEnum.INTEGRAL);
					}

					if (filtros.containsKey("carroLevaParaEscola")) {
						String carro = filtros.get("carroLevaParaEscola").toString();
						filtros.put("carroLevaParaEscola", carroService.findByName(carro));
					}

					if (filtros.containsKey("carroPegaEscola")) {
						String carro = filtros.get("carroPegaEscola").toString();
						filtros.put("carroPegaEscola", carroService.findByName(carro));
					}

					
					if (filtros.containsKey("escola")) {
					    String escolaSelecionada = filtros.get("escola").toString();
					    
					    EscolaEnum escolaEnum = EscolaEnum.valueOf(escolaSelecionada);
					    filtros.put("escola", escolaEnum);
					    
					    if (escolaEnum != null) {
					        filtros.put("escola", escolaEnum);
					    } else {
					        filtros.remove("escola"); // opcional
					    }
					}

					if (filtros.containsKey("serie")) {
						if (filtros.get("serie").equals(Serie.JARDIM_I.toString())) {
							filtros.put("serie", Serie.JARDIM_I);
						} else if (filtros.get("serie").equals(Serie.JARDIM_II.toString())) {
							filtros.put("serie", Serie.JARDIM_II);
						} else if (filtros.get("serie").equals(Serie.MATERNAL.toString())) {
							filtros.put("serie", Serie.MATERNAL);
						} else if (filtros.get("serie").equals(Serie.PRE.toString())) {
							filtros.put("serie", Serie.PRE);
						} else if (filtros.get("serie").equals(Serie.PRIMEIRO_ANO.toString())) {
							filtros.put("serie", Serie.PRIMEIRO_ANO);
						} else if (filtros.get("serie").equals(Serie.SEGUNDO_ANO.toString())) {
							filtros.put("serie", Serie.SEGUNDO_ANO);
						} else if (filtros.get("serie").equals(Serie.TERCEIRO_ANO.toString())) {
							filtros.put("serie", Serie.TERCEIRO_ANO);
						} else if (filtros.get("serie").equals(Serie.QUARTO_ANO.toString())) {
							filtros.put("serie", Serie.QUARTO_ANO);
						} else if (filtros.get("serie").equals(Serie.QUINTO_ANO.toString())) {
							filtros.put("serie", Serie.QUINTO_ANO);
						}

					}

					String orderByParam = (order != null) ? order : "id";
					String orderParam = ("ASCENDING".equals(so.name())) ? "asc" : "desc";

					List<Aluno> ol = alunoService.find(first, pageSize, orderByParam, orderParam, filtros);
					// valorTotal = sumAll(ol);
					if (ol != null && ol.size() > 0) {
						long count = alunoService.count(filtros);
						lazyListDataModel.setRowCount((int) count);
						total = count;

						// FacesContext.getCurrentInstance().getPartialViewContext().getRenderIds().add("tbl:total");
						// RequestContext.getCurrentInstance().update("tbl:total");

						return ol;
					}
					long count = alunoService.count(filtros);
					total = count;
					// FacesContext.getCurrentInstance().getPartialViewContext().getRenderIds().add("tbl:total");
					// RequestContext.getCurrentInstance().update("tbl:total");
					this.setRowCount((int) count);
					return null;

				}
			};
			long count = alunoService.count(null);
			total = count;
			// FacesContext.getCurrentInstance().getPartialViewContext().getRenderIds().add("tbl:total");
			// RequestContext.getCurrentInstance().update("tbl:total");
			lazyListDataModel.setRowCount((int) count);

		}

		return lazyListDataModel;

	}

	public LazyDataModel<Aluno> getLazyDataModelRoot() {
		if (lazyListDataModelRoot == null) {

			lazyListDataModelRoot = new LazyDataModel<Aluno>() {

				@Override
				public Aluno getRowData(String rowKey) {
					return alunoService.findById(Long.valueOf(rowKey));
				}

				@Override
				public Object getRowKey(Aluno al) {
					return al.getId();
				}

				@Override
				public List<Aluno> load(int first, int pageSize, String order, SortOrder so,
						Map<String, Object> where) {

					Map<String, Object> filtros = new HashMap<String, Object>();

					filtros.putAll(where);
					if (filtros.containsKey("nomeAluno")) {
						filtros.put("nomeAluno", ((String) filtros.get("nomeAluno")).toUpperCase());
					}

					if (filtros.containsKey("periodo")) {
						filtros.put("periodo", filtros.get("periodo").equals("MANHA") ? PerioddoEnum.MANHA
								: filtros.get("periodo").equals("TARDE") ? PerioddoEnum.TARDE : PerioddoEnum.INTEGRAL);
					}

					if (filtros.containsKey("carroLevaParaEscola")) {
						String carro = filtros.get("carroLevaParaEscola").toString();
						filtros.put("carroLevaParaEscola", carroService.findByName(carro));
					}

					if (filtros.containsKey("carroPegaEscola")) {
						String carro = filtros.get("carroPegaEscola").toString();
						filtros.put("carroPegaEscola", carroService.findByName(carro));
					}


					if (filtros.containsKey("escola")) {
					    String escolaSelecionada = filtros.get("escola").toString();
					    
					    EscolaEnum escolaEnum = EscolaEnum.valueOf(escolaSelecionada);
					    filtros.put("escola", escolaEnum);
					    
					    if (escolaEnum != null) {
					        filtros.put("escola", escolaEnum);
					    } else {
					        filtros.remove("escola"); // opcional
					    }
					}

					if (filtros.containsKey("serie")) {
						if (filtros.get("serie").equals(Serie.JARDIM_I.toString())) {
							filtros.put("serie", Serie.JARDIM_I);
						} else if (filtros.get("serie").equals(Serie.JARDIM_II.toString())) {
							filtros.put("serie", Serie.JARDIM_II);
						} else if (filtros.get("serie").equals(Serie.MATERNAL.toString())) {
							filtros.put("serie", Serie.MATERNAL);
						} else if (filtros.get("serie").equals(Serie.PRE.toString())) {
							filtros.put("serie", Serie.PRE);
						} else if (filtros.get("serie").equals(Serie.PRIMEIRO_ANO.toString())) {
							filtros.put("serie", Serie.PRIMEIRO_ANO);
						} else if (filtros.get("serie").equals(Serie.SEGUNDO_ANO.toString())) {
							filtros.put("serie", Serie.SEGUNDO_ANO);
						} else if (filtros.get("serie").equals(Serie.TERCEIRO_ANO.toString())) {
							filtros.put("serie", Serie.TERCEIRO_ANO);
						} else if (filtros.get("serie").equals(Serie.QUARTO_ANO.toString())) {
							filtros.put("serie", Serie.QUARTO_ANO);
						} else if (filtros.get("serie").equals(Serie.QUINTO_ANO.toString())) {
							filtros.put("serie", Serie.QUINTO_ANO);
						}

					}

					if (filtros.containsKey("anoLetivo")) {
						try {
							filtros.put("anoLetivo", Integer.parseInt((String) filtros.get("anoLetivo")));
						} catch (Exception e) {

						}

					}

					String orderByParam = (order != null) ? order : "id";
					String orderParam = ("ASCENDING".equals(so.name())) ? "asc" : "desc";

					List<Aluno> ol = alunoService.find(first, pageSize, orderByParam, orderParam, filtros);
					// valorTotal = sumAll(ol);
					if (ol != null && ol.size() > 0) {
						long count = alunoService.count(filtros);
						lazyListDataModelRoot.setRowCount((int) count);
						total = count;

						// FacesContext.getCurrentInstance().getPartialViewContext().getRenderIds().add("tbl:total");
						// RequestContext.getCurrentInstance().update("tbl:total");

						return ol;
					}
					long count = alunoService.count(filtros);
					total = count;
					// FacesContext.getCurrentInstance().getPartialViewContext().getRenderIds().add("tbl:total");
					// RequestContext.getCurrentInstance().update("tbl:total");
					this.setRowCount((int) count);
					return null;

				}
			};
			long count = alunoService.count(null);
			total = count;
			// FacesContext.getCurrentInstance().getPartialViewContext().getRenderIds().add("tbl:total");
			// RequestContext.getCurrentInstance().update("tbl:total");
			lazyListDataModelRoot.setRowCount((int) count);

		}

		return lazyListDataModelRoot;
	}

	public List<PromessaPagamentoBoleto> getPromessasContrato(Aluno aluno) {
		List<PromessaPagamentoBoleto> promessas = new ArrayList<>();
		if (aluno.getId() != null) {
			promessas = promessaPagamentoService.findByAluno(aluno.getId());
		}
		
		return promessas;
	}
	
	public List<PromessaPagamentoBoleto> getPromessasContratoAberta(Aluno aluno) {
		List<PromessaPagamentoBoleto> promessas = new ArrayList<>();
		if (aluno != null && aluno.getId() != null) {
			promessas = promessaPagamentoService.findByAluno(aluno.getId(),true);
		}
		
		return promessas;
	}
	
	public boolean possuiPromessaAberta(Aluno aluno) {
		return !getPromessasContratoAberta(aluno).isEmpty();
	}

	public void adicionarPromessa(Aluno aluno) {
		promessaNova.setAluno(aluno);
		promessaNova.setAtivo(true);

		promessaPagamentoService.save(promessaNova);

		promessaNova = new PromessaPagamentoBoleto();

	}
	
	public void removerPromessa(PromessaPagamentoBoleto promessa){
		promessaPagamentoService.remove(promessa);
	}

	public void adicionarNovoContrato(Aluno aluno) {
		ContratoAluno contAntigo = aluno.getUltimoContrato();
		ContratoAluno novoContrato = null;
		if (contAntigo != null) {
			novoContrato = aluno.getUltimoContrato().clone();
		} else {
			novoContrato = new ContratoAluno();
		}

		novoContrato.setAno((short) configuracao.getAnoRematricula());
		novoContrato.setCnabEnviado(false);
		novoContrato.setCancelado(false);
		novoContrato.setDataCancelamento(null);
		novoContrato.setBoletos(null);
		novoContrato.setContratoTerminado(false);
		novoContrato.setDataCriacaoContrato(new Date());
		novoContrato.setEnviadoSPC(false);
		novoContrato.setEnviadoParaCobrancaCDL(false);

		String ano = String.valueOf(novoContrato.getAno());
		String finalANo = ano.substring(ano.length() - 2, ano.length());
		String numeroUltimoContrato = "01";
		if (aluno.getContratos() != null) {
			for (ContratoAluno contratt : aluno.getContratos()) {
				if (contratt.getNumero() != null && !contratt.getNumero().equalsIgnoreCase("")) {
					if (contratt.getAno() == novoContrato.getAno()) {
						String numeroContratt = contratt.getNumero();
						numeroContratt = numeroContratt.substring(numeroContratt.length() - 2, numeroContratt.length());
						if (Integer.parseInt(numeroContratt) > Integer.parseInt(numeroUltimoContrato)) {
							numeroUltimoContrato = numeroContratt;
						}
					}
				}
				int numeroNovo = Integer.parseInt(numeroUltimoContrato);
				numeroNovo++;
				numeroUltimoContrato = String.valueOf(numeroNovo);
			}
		}

		String numero = finalANo + aluno.getCodigo() + "0" + numeroUltimoContrato;
		novoContrato.setNumero(numero);

		aluno = alunoService.adicionarContrato(aluno, novoContrato);
		this.aluno = aluno;
	}

	private Double sumAll(List<Aluno> alunos) {
		Double total = 0D;
		try {
			for (Aluno a : alunos) {

				total += a.getContratoVigente().getValorMensal();
			}

		} catch (Exception e) {

		}
		return total;
	}

	public void enviarEmailBoletoAtualEAtrasado(final Long idAluno) {
		new Thread() {
			@Override
			public void run() {
				EnviadorEmail email = new EnviadorEmail();
				email.enviarEmailBoletosMesAtualEAtrasados(idAluno);
			}
		}.start();
	}

	public double valorTotal(Aluno aluno) {
		if (aluno != null && aluno.getContratoVigente().getNumeroParcelas() != null) {
			return aluno.getContratoVigente().getValorMensal() * aluno.getContratoVigente().getNumeroParcelas();
		} else {
			return 0;
		}
	}

	public LazyDataModel<Aluno> getLazyDataModelExAlunos() {
		if (lazyListDataModelExAlunos == null) {

			lazyListDataModelExAlunos = new LazyDataModel<Aluno>() {

				@Override
				public Aluno getRowData(String rowKey) {
					return alunoService.findById(Long.valueOf(rowKey));
				}

				@Override
				public Object getRowKey(Aluno al) {
					return al.getId();
				}

				@Override
				public List<Aluno> load(int first, int pageSize, String order, SortOrder so,
						Map<String, Object> where) {

					Map<String, Object> filtros = new HashMap<String, Object>();

					filtros.putAll(where);
					filtros.put("removido", true);
					if (filtros.containsKey("periodo")) {
						filtros.put("periodo", filtros.get("periodo").equals("MANHA") ? PerioddoEnum.MANHA
								: filtros.get("periodo").equals("TARDE") ? PerioddoEnum.TARDE : PerioddoEnum.INTEGRAL);
					}

					if (filtros.containsKey("serie")) {
						if (filtros.get("serie").equals(Serie.JARDIM_I.toString())) {
							filtros.put("serie", Serie.JARDIM_I);
						} else if (filtros.get("serie").equals(Serie.JARDIM_II.toString())) {
							filtros.put("serie", Serie.JARDIM_II);
						} else if (filtros.get("serie").equals(Serie.MATERNAL.toString())) {
							filtros.put("serie", Serie.MATERNAL);
						} else if (filtros.get("serie").equals(Serie.PRE.toString())) {
							filtros.put("serie", Serie.PRE);
						} else if (filtros.get("serie").equals(Serie.PRIMEIRO_ANO.toString())) {
							filtros.put("serie", Serie.PRIMEIRO_ANO);
						} else if (filtros.get("serie").equals(Serie.SEGUNDO_ANO.toString())) {
							filtros.put("serie", Serie.SEGUNDO_ANO);
						} else if (filtros.get("serie").equals(Serie.TERCEIRO_ANO.toString())) {
							filtros.put("serie", Serie.TERCEIRO_ANO);
						} else if (filtros.get("serie").equals(Serie.QUARTO_ANO.toString())) {
							filtros.put("serie", Serie.QUARTO_ANO);
						} else if (filtros.get("serie").equals(Serie.QUINTO_ANO.toString())) {
							filtros.put("serie", Serie.QUINTO_ANO);
						}

					}

					String orderByParam = (order != null) ? order : "id";
					String orderParam = ("ASCENDING".equals(so.name())) ? "asc" : "desc";

					List<Aluno> ol = alunoService.find(first, pageSize, orderByParam, orderParam, filtros);
					if (ol != null && ol.size() > 0) {
						lazyListDataModelExAlunos.setRowCount((int) alunoService.count(filtros));
						return ol;
					}

					this.setRowCount((int) alunoService.count(filtros));
					return null;

				}
			};
			lazyListDataModelExAlunos.setRowCount((int) alunoService.count(null));

		}

		return lazyListDataModelExAlunos;

	}

	public LazyDataModel<Aluno> getLazyDataModelUltimoAnoLetivo() {
		if (lazyListDataModelUltimoAnoLetivo == null) {

			lazyListDataModelUltimoAnoLetivo = new LazyDataModel<Aluno>() {

				@Override
				public Aluno getRowData(String rowKey) {
					return alunoService.findById(Long.valueOf(rowKey));
				}

				@Override
				public Object getRowKey(Aluno al) {
					return al.getId();
				}

				@Override
				public List<Aluno> load(int first, int pageSize, String order, SortOrder so,
						Map<String, Object> where) {

					Map<String, Object> filtros = new HashMap<String, Object>();

					filtros.putAll(where);

					filtros.put("anoLetivo", configuracao.getAnoLetivo() - 1);

					if (filtros.containsKey("periodo")) {
						filtros.put("periodo", filtros.get("periodo").equals("MANHA") ? PerioddoEnum.MANHA
								: filtros.get("periodo").equals("TARDE") ? PerioddoEnum.TARDE : PerioddoEnum.INTEGRAL);
					}

					if (filtros.containsKey("serie")) {
						if (filtros.get("serie").equals(Serie.JARDIM_I.toString())) {
							filtros.put("serie", Serie.JARDIM_I);
						} else if (filtros.get("serie").equals(Serie.JARDIM_II.toString())) {
							filtros.put("serie", Serie.JARDIM_II);
						} else if (filtros.get("serie").equals(Serie.MATERNAL.toString())) {
							filtros.put("serie", Serie.MATERNAL);
						} else if (filtros.get("serie").equals(Serie.PRE.toString())) {
							filtros.put("serie", Serie.PRE);
						} else if (filtros.get("serie").equals(Serie.PRIMEIRO_ANO.toString())) {
							filtros.put("serie", Serie.PRIMEIRO_ANO);
						} else if (filtros.get("serie").equals(Serie.SEGUNDO_ANO.toString())) {
							filtros.put("serie", Serie.SEGUNDO_ANO);
						} else if (filtros.get("serie").equals(Serie.TERCEIRO_ANO.toString())) {
							filtros.put("serie", Serie.TERCEIRO_ANO);
						} else if (filtros.get("serie").equals(Serie.QUARTO_ANO.toString())) {
							filtros.put("serie", Serie.QUARTO_ANO);
						} else if (filtros.get("serie").equals(Serie.QUINTO_ANO.toString())) {
							filtros.put("serie", Serie.QUINTO_ANO);
						}

					}

					String orderByParam = (order != null) ? order : "id";
					String orderParam = ("ASCENDING".equals(so.name())) ? "asc" : "desc";

					List<Aluno> ol = alunoService.find(first, pageSize, orderByParam, orderParam, filtros);

					if (ol != null && ol.size() > 0) {
						lazyListDataModelUltimoAnoLetivo.setRowCount((int) alunoService.count(filtros));
						return ol;
					}

					this.setRowCount((int) alunoService.count(filtros));
					return null;

				}
			};
			lazyListDataModelUltimoAnoLetivo.setRowCount((int) alunoService.count(null));

		}

		return lazyListDataModelUltimoAnoLetivo;

	}

	public boolean estaEmUmaTurma(long idAluno) {
		boolean estaNaTurma = alunoService.estaEmUmaTUrma(idAluno);
		return estaNaTurma;
	}

	private Float maior(Float float1, Float float2) {
		return float1 > float2 ? float1 : float2;
	}

	private String mostraNotas(Float nota) {
		if (nota == null || nota == 0) {
			return "";
		} else {
			return String.valueOf(Math.round(nota * 100) / 100);
		}
	}

	private Float media(Float... notas) {
		int qtade = 0;
		float sum = 0;
		for (Float f : notas) {
			sum += f;
			qtade++;
		}
		return qtade > 0 ? sum / qtade : 0;
	}

	public float getNota(DisciplinaEnum disciplina, BimestreEnum bimestre) {
		return alunoService.getNota(aluno.getId(), disciplina, bimestre, false);
	}

	public List<Custo> getHistoricoAluno(Aluno aluno) {
		return alunoService.getHistoricoAluno(aluno);
	}

	public boolean renderDisciplina(int ordinal) {
		if (getDisciplinaSel() == null) {
			return true;
		}

		return ordinal == getDisciplinaSel().ordinal();
	}

	public void saveAvaliacaoAluno(AlunoAvaliacao alav) {
		avaliacaoService.saveAlunoAvaliacao(alav);
	}

	public void saveAvaliacaoAluno(Long idAluAv, Float nota) {
		avaliacaoService.saveAlunoAvaliacao(idAluAv, nota);
	}

	public HashMap<String, String> montarAtestadoNegativoDebito(Aluno aluno) {
		DateFormat formatador = DateFormat.getDateInstance(DateFormat.FULL, new Locale("pt", "BR"));
		String dataExtenso = formatador.format(new Date());

		HashMap<String, String> trocas = new HashMap<>();
		trocas.put("adonainomealuno", aluno.getNomeAluno());
		trocas.put("adonaiturma", aluno.getSerie().getName());
		trocas.put("adonaiperiodo", aluno.getPeriodo().getName());
		trocas.put("adonaidata", dataExtenso);
		trocas.put("adonaicpfresponsavel", aluno.getContratoVigente().getCpfResponsavel());
		trocas.put("adonainomeresponsavel", aluno.getContratoVigente().getNomeResponsavel());

		return trocas;
	}

	public HashMap<String, String> montarAtestadoVaga(Aluno aluno) {
		DateFormat formatador = DateFormat.getDateInstance(DateFormat.FULL, new Locale("pt", "BR"));
		String dataExtenso = formatador.format(new Date());

		HashMap<String, String> trocas = new HashMap<>();
		trocas.put("adonainomealuno", aluno.getNomeAluno());
		trocas.put("adonaiturma", aluno.getSerie().getName());
		trocas.put("adonaiperiodo", aluno.getPeriodo().getName());
		trocas.put("adonaidata", dataExtenso);

		return trocas;
	}

	public HashMap<String, String> montarContrato(Aluno aluno, ContratoAluno contrato) {
		DateFormat formatador = DateFormat.getDateInstance(DateFormat.FULL, new Locale("pt", "BR"));
		String dataExtenso = formatador.format(new Date());
		Calendar dataLim = Calendar.getInstance();
		dataLim.add(Calendar.MONTH, 1);

		DateFormat fomatadorData = DateFormat.getDateInstance(DateFormat.DEFAULT, new Locale("pt", "BR"));
		String aniversario = fomatadorData.format(aluno.getDataNascimento());

		HashMap<String, String> trocas = new HashMap<>();
		if (aluno.getRematricular() != null && aluno.getRematricular()) {
			trocas.put("#ANOCONTRATO", configuracao.getAnoRematricula() + "");
		} else {
			trocas.put("#ANOCONTRATO", configuracao.getAnoLetivo() + "");
		}
		trocas.put("#CONTRATANTECID", "Palhoça"); // TODO COLOCAR CIDADE DO
													// Contratado
		trocas.put("#DATAEXTENSO", dataExtenso);

		trocas.put("#CONTRATANTENOME", contrato.getNomeResponsavel());
		trocas.put("#CONTRATANTERG", contrato.getRgResponsavel());
		trocas.put("#CONTRATANTECPF", org.escolar.util.Formatador.formataCpf(contrato.getCpfResponsavel()));

		if (aluno.getEnderecoAluno() != null && !aluno.getEnderecoAluno().equalsIgnoreCase("")) {
			trocas.put("transalru", aluno.getEnderecoAluno());
		} else {
			trocas.put("transalru", contrato.getEndereco() + ", " + contrato.getBairro());
		}

		trocas.put("#CONTRATANTERUA", contrato.getEndereco() + ", " + contrato.getBairro());

		String nomeAluno = aluno.getNomeAluno();
		if (aluno.getIrmao1() != null) {
			nomeAluno += ", " + aluno.getIrmao1().getNomeAluno();
		}
		if (aluno.getIrmao2() != null) {
			nomeAluno += ", " + aluno.getIrmao2().getNomeAluno();
		}
		if (aluno.getIrmao3() != null) {
			nomeAluno += ", " + aluno.getIrmao3().getNomeAluno();
		}
		if (aluno.getIrmao4() != null) {
			nomeAluno += ", " + aluno.getIrmao4().getNomeAluno();
		}

		trocas.put("#TRANSPORTADONOME", nomeAluno);
		trocas.put("#nomecrianca", nomeAluno);
		trocas.put("#TRANSPORTADORUA", contrato.getEndereco() + ", " + contrato.getBairro());
		trocas.put("#TRANSPORTADOESCOLA", aluno.getEscola().getName());
		trocas.put("#escola", aluno.getEscola().getName());

		trocas.put("#nascimento", aniversario);
		trocas.put("#CONTRATANTERUA", contrato.getEndereco() + ", " + contrato.getBairro());

		String periodo1 = "";
		if (aluno.getPeriodo().equals(PerioddoEnum.INTEGRAL) || aluno.getPeriodo().equals(PerioddoEnum.MANHA)) {
			periodo1 = "06:30";
		} else {
			periodo1 = "11:30";
		}
		String periodo2 = "";
		if (aluno.getPeriodo().equals(PerioddoEnum.INTEGRAL) || aluno.getPeriodo().equals(PerioddoEnum.TARDE)) {
			periodo2 = "19:30";
		} else {
			periodo2 = "13:30";
		}

		trocas.put("#DADOSGERAISHORARIO1", periodo1);
		trocas.put("#DADOSGERAISHORARIO2", periodo2);
		trocas.put("#DADOSGERAISMES1", getMesInicioPagamento(aluno, contrato));
		trocas.put("#DADOSGERAISMES2", "Dezembro");
		trocas.put("#DADOSGERAISPARCELAS", contrato.getNumeroParcelas() + "");
		trocas.put("#DADOSGERAISTOTAL", org.escolar.util.Formatador.formataValorBR(valorTotal(aluno)));
		trocas.put("#DADOSGERAISTOTALEXTENSO", cw.write(new BigDecimal(valorTotal(aluno))));
		trocas.put("#DADOSGERAISQTADEPARCELAS", contrato.getNumeroParcelas() + "");
		trocas.put("parexten", cw.write(new BigDecimal(contrato.getValorMensal())));
		trocas.put("#DADOSGERAISPARCELA", org.escolar.util.Formatador.formataValorBR(contrato.getValorMensal()));/// valor
																			/// da
																			/// parcela

		String idaEVolta = "CLAUSULA 6ª – O CONTRATANTE compromete-se a deixar o TRANSPORTADO pronto e aguardando pelo CONTRATADO no endereço e hora combinada, ou seja, na rua  #CONTRATANTERUA   as #DADOSGERAISHORARIO1,  não tolerando qualquer tipo de atraso ou mudança de endereço.";
		String ida = "CLAUSULA 6ª - O CONTRATADO SO SE RESPONSABILIZARA PELO TRANSPORTE DE IDA PARA A ESCOLA, O TRANSPORTE DE VOLTA DA ESCOLA È DE RESPONSABILIDADE DO CONTRATANTE.";
		String volta = "CLAUSULA 6ªB – O CONTRATADO SO SE RESPONSABILIZARA PELO TRANSPORTE DE VOLTA DA ESCOLA, O TRANSPORTE DE IDA PARA A ESCOLA È DE RESPONSABILIDADE DO CONTRATANTE.";

		switch (aluno.getIdaVolta()) {
		case 0:
			trocas.put("#TIPOCONTRATO", idaEVolta);
			break;

		case 1:
			trocas.put("#TIPOCONTRATO", ida);
			break;

		case 2:
			trocas.put("#TIPOCONTRATO", volta);
			break;

		default:
			trocas.put("#TIPOCONTRATO", idaEVolta);
			break;
		}

		return trocas;
	}

	public String getNomeResponsavelDevedor(Aluno al) {
		String nomeResponsavelDev = "";
		for (ContratoAluno ca : al.getContratos()) {
			nomeResponsavelDev = ca.getNomeResponsavel();
			//nomeResponsavelDev += "// \n";
			//nomeResponsavelDev += " <br>";
		}
		return nomeResponsavelDev;

	}
	
	public String getCPFResponsavelDevedor(Aluno al){
		String nomeResponsavelDev = "";
		for(ContratoAluno ca: al.getContratos()){
			nomeResponsavelDev = ca.getCpfResponsavel();
		}
		return nomeResponsavelDev;
		
	}
	
	public String getTemIrmao(Aluno al) {
		if(al.getIrmao1() != null) {
			return "Sim";
		}else {
			return "Não";
		}

	}
	
	public String getNomeResponsavelDevedor(Aluno al, int ano) {
		String nomeResponsavelDev = "";
		ContratoAluno ca =  al.getContratoVigente(ano);
		nomeResponsavelDev += ca.getNomeResponsavel();
		if(nomeResponsavelDev != null && !nomeResponsavelDev.equalsIgnoreCase("")){
			return nomeResponsavelDev;
		}

		for (ContratoAluno ca2 : al.getContratos()) {
			nomeResponsavelDev = ca2.getNomeResponsavel();
		}
		return nomeResponsavelDev;
	}

	public boolean alunoCadastrado(Aluno al) {
		if (aluno.getId() != null) {
			return true;
		} else {
			return false;
		}
	}

	public HashMap<String, String> montarContrato(ContratoAluno contrato) {
		DateFormat formatador = DateFormat.getDateInstance(DateFormat.FULL, new Locale("pt", "BR"));
		String dataExtenso = formatador.format(new Date());
		Calendar dataLim = Calendar.getInstance();
		dataLim.add(Calendar.MONTH, 1);

		DateFormat fomatadorData = DateFormat.getDateInstance(DateFormat.DEFAULT, new Locale("pt", "BR"));
		String aniversario = "";
		if (aluno.getDataNascimento() != null) {
			aniversario = fomatadorData.format(aluno.getDataNascimento());
		}

		HashMap<String, String> trocas = new HashMap<>();
		if (contrato.getAluno().getRematricular() != null && contrato.getAluno().getRematricular()) {
			trocas.put("#ANOCONTRATO", configuracao.getAnoRematricula() + "");
		} else {
			trocas.put("#ANOCONTRATO", contrato.getAno() + "");
		}
		trocas.put("#CONTRATANTECID", "Palhoça"); // TODO COLOCAR CIDADE DO
													// Contratado
		trocas.put("#DATAEXTENSO", dataExtenso);

		trocas.put("#CONTRATANTENOME", contrato.getNomeResponsavel());
		trocas.put("#CONTRATANTERG", contrato.getRgResponsavel());
		trocas.put("#CONTRATANTECPF", org.escolar.util.Formatador.formataCpf(contrato.getCpfResponsavel()));

		if (contrato.getAluno().getEnderecoAluno() != null
				&& !contrato.getAluno().getEnderecoAluno().equalsIgnoreCase("")) {
			trocas.put("transalru", contrato.getAluno().getEnderecoAluno());
		} else {
			trocas.put("transalru", contrato.getEndereco() + ", " + contrato.getBairro());
		}

		trocas.put("#CONTRATANTERUA", contrato.getEndereco() + ", " + contrato.getBairro());

		String nomeAluno = contrato.getAluno().getNomeAluno();
		if (contrato.getAluno().getIrmao1() != null) {
			nomeAluno += ", " + contrato.getAluno().getIrmao1().getNomeAluno();
		}
		if (contrato.getAluno().getIrmao2() != null) {
			nomeAluno += ", " + contrato.getAluno().getIrmao2().getNomeAluno();
		}
		if (contrato.getAluno().getIrmao3() != null) {
			nomeAluno += ", " + contrato.getAluno().getIrmao3().getNomeAluno();
		}
		if (contrato.getAluno().getIrmao4() != null) {
			nomeAluno += ", " + contrato.getAluno().getIrmao4().getNomeAluno();
		}

		trocas.put("#TRANSPORTADONOME", nomeAluno);
		trocas.put("#nomecrianca", nomeAluno);
		trocas.put("#TRANSPORTADORUA", contrato.getEndereco() + ", " + contrato.getBairro());
		trocas.put("#TRANSPORTADOESCOLA", contrato.getAluno().getEscola().getName());
		trocas.put("#escola", contrato.getAluno().getEscola().getName());

		trocas.put("#nascimento", aniversario);
		trocas.put("#CONTRATANTERUA", contrato.getEndereco() + ", " + contrato.getBairro());

		String periodo1 = "";
		if (contrato.getAluno().getPeriodo().equals(PerioddoEnum.INTEGRAL)
				|| contrato.getAluno().getPeriodo().equals(PerioddoEnum.MANHA)) {
			periodo1 = "06:30";
		} else {
			periodo1 = "11:30";
		}
		String periodo2 = "";
		if (contrato.getAluno().getPeriodo().equals(PerioddoEnum.INTEGRAL)
				|| contrato.getAluno().getPeriodo().equals(PerioddoEnum.TARDE)) {
			periodo2 = "19:30";
		} else {
			periodo2 = "13:30";
		}

		trocas.put("#DADOSGERAISHORARIO1", periodo1);
		trocas.put("#DADOSGERAISHORARIO2", periodo2);
		trocas.put("#DADOSGERAISMES1", getMesInicioPagamento(contrato.getAluno(), contrato));
		trocas.put("#DADOSGERAISMES2", "Dezembro");
		trocas.put("#DADOSGERAISPARCELAS", contrato.getNumeroParcelas() + "");
		trocas.put("#DADOSGERAISTOTAL", org.escolar.util.Formatador.formataValorBR(valorTotal(contrato.getAluno())));
		trocas.put("#DADOSGERAISTOTALEXTENSO", cw.write(new BigDecimal(valorTotal(contrato.getAluno()))));
		trocas.put("#DADOSGERAISQTADEPARCELAS", contrato.getNumeroParcelas() + "");
		trocas.put("parexten", cw.write(new BigDecimal(contrato.getValorMensal())));
		trocas.put("#DADOSGERAISPARCELA", org.escolar.util.Formatador.formataValorBR(contrato.getValorMensal()));/// valor
																			/// da
																			/// parcela

		String idaEVolta = "CLAUSULA 6ª – O CONTRATANTE compromete-se a deixar o TRANSPORTADO pronto e aguardando pelo CONTRATADO no endereço e hora combinada, ou seja, na rua  #CONTRATANTERUA   as #DADOSGERAISHORARIO1,  não tolerando qualquer tipo de atraso ou mudança de endereço.";
		idaEVolta = idaEVolta.replace("#DADOSGERAISHORARIO1", periodo1);
		idaEVolta = idaEVolta.replace("#CONTRATANTERUA", contrato.getEndereco());

		String ida = "CLAUSULA 6ª - O CONTRATADO SO SE RESPONSABILIZARA PELO TRANSPORTE DE IDA PARA A ESCOLA, O TRANSPORTE DE VOLTA DA ESCOLA È DE RESPONSABILIDADE DO CONTRATANTE.";
		String volta = "CLAUSULA 6ªB – O CONTRATADO SO SE RESPONSABILIZARA PELO TRANSPORTE DE VOLTA DA ESCOLA, O TRANSPORTE DE IDA PARA A ESCOLA È DE RESPONSABILIDADE DO CONTRATANTE.";

		switch (contrato.getAluno().getIdaVolta()) {
		case 0:
			trocas.put("#TIPOCONTRATO", idaEVolta);
			break;

		case 1:
			trocas.put("#TIPOCONTRATO", ida);
			break;

		case 2:
			trocas.put("#TIPOCONTRATO", volta);
			break;

		default:
			trocas.put("#TIPOCONTRATO", idaEVolta);
			break;
		}

		return trocas;
	}

	// Regras especiais de aviso por escola na ficha de rematricula. Centraliza
	// aqui pra ficar facil de achar/mexer quando surgir regra nova (adicionar
	// mais um "else if" com a condicao da escola).
	private String montarAvisoEscola(Aluno aluno, int ano) {
		if (aluno.getEscola() == null) {
			return "";
		}

		// Caso especifico: Davi Pedro dos Santos (id 92111), Elcana -- so
		// conseguimos fazer a ida pra esse aluno em particular.
		if (aluno.getId() != null && aluno.getId() == 92111L) {
			return "Davi, conseguimos fazer somente a IDA para o Colégio Elcana. Caso precise de ida e volta, será necessário mudar de escola.";
		}

		if (aluno.getEscola().equals(EscolaEnum.CEMA) || aluno.getEscola().equals(EscolaEnum.MULTIPLA_ESCOLHA)) {
			return "Informamos que a partir de " + ano + ", não realizaremos o transporte para o Colégio "
					+ aluno.getEscola().getName()
					+ ". Entre em contato para consultar a disponibilidade de transporte para outras escolas.";
		}

		if (aluno.getEscola().equals(EscolaEnum.RODA_PIAO)) {
			return "Conseguimos realizar o transporte para o Colégio " + aluno.getEscola().getName()
					+ " somente no período da manhã. Favor ligar para combinar sobre a volta.";
		}

		boolean bairroRestrito = aluno.getBairroAluno() != null
				&& (aluno.getBairroAluno().equals(BairroEnum.VALE_VERDE)
						|| aluno.getBairroAluno().equals(BairroEnum.TERRA_NOVA)
						|| aluno.getBairroAluno().equals(BairroEnum.MORADAS)
						|| aluno.getBairroAluno().equals(BairroEnum.JARDINS));
		boolean escolaRestrita = aluno.getEscola().equals(EscolaEnum.ELCANA)
				|| aluno.getEscola().equals(EscolaEnum.N_S_FATIMA)
				|| aluno.getEscola().equals(EscolaEnum.NICOLINA);
		if (bairroRestrito && escolaRestrita) {
			return "Conseguimos fazer somente a IDA para o Colégio " + aluno.getEscola().getName()
					+ ". Caso precise de ida e volta, será necessário mudar de escola.";
		}

		return "";
	}

	public HashMap<String, String> montarContratoRematricula(Aluno aluno, ContratoAluno contrato) {

		DateFormat formatador = DateFormat.getDateInstance(DateFormat.FULL, new Locale("pt", "BR"));
		String dataExtenso = formatador.format(new Date());
		Calendar dataLim = Calendar.getInstance();
		dataLim.add(Calendar.MONTH, 1);
		// Usa o ano do contrato que foi efetivamente gerado/passado, em vez de
		// re-adivinhar pela flag aluno.getRematricular() (que não reflete o
		// contexto da chamada e fazia mostrar 2026 -- e junto, buscar preco
		// pra 2026, que nao existe mais na tabela, gerando valor zerado).
		int ano = contrato.getAno();
		Calendar calendar = Calendar.getInstance();
		DateFormat fomatadorData = DateFormat.getDateInstance(DateFormat.DEFAULT, new Locale("pt", "BR"));
		int anoNascimento = 0;
		String aniversario = null;
		if (aluno.getDataNascimento() != null) {
			Calendar calendarNascimento = Calendar.getInstance();
			calendarNascimento.setTime(aluno.getDataNascimento());
			anoNascimento = calendarNascimento.get(Calendar.YEAR);
			aniversario = fomatadorData.format(aluno.getDataNascimento());

		}
		HashMap<String, String> trocas = new HashMap<>();
		trocas.put("#ANOCONTRATO", ano + "");
		trocas.put("#CONTRATANTECID", "Palhoca"); // TODO COLOCAR CIDADE DO
													// Contratado
		trocas.put("#DATAEXTENSO", dataExtenso);

		trocas.put("#CONTRATANTENOME", contrato.getNomeResponsavel());
		trocas.put("#CONTRATANTERG", contrato.getRgResponsavel());
		trocas.put("#CONTRATANTECPF", contrato.getCpfResponsavel());
		trocas.put("#CONTRATANTERUA", contrato.getEndereco() + ", " + contrato.getBairro());
		boolean devedor = devedorService.isdevedor(aluno);

		if (devedor) {
			trocas.put("atencaodevedor",
					"ATENÇÃO! Consta em nosso sistema débitos pendentes relativos ao transporte escolar do ano letivo de "
							+ ano + ".");

			trocas.put("devedormensagem", "Caso já tenha efetuado o pagamento favor desconsiderar o aviso acima.");
			trocas.put("finalmensagem",
					"Informamos que a rematrícula do seu filho(a) está condicionada quitação total das parcelas em aberto até 31/12/"
							+ ano
							+ ". Para acertar os valores em aberto favor entrar em contato com o financeiro através do telefones 3093-0042(whatsapp)");
		}

		trocas.put("avisoescola", montarAvisoEscola(aluno, ano));

		if (!devedor) {
			trocas.put("atencaodevedor", "");
			trocas.put("devedormensagem", "");
			trocas.put("finalmensagem", "");
		}

		trocas.put("cidaderesp", "");
		trocas.put("ruaaluno", aluno.getEnderecoAluno());
		trocas.put("BAIRROALUNO", aluno.getBairroAluno().getName());
		trocas.put("valorjaneiro", getValor(1, aluno, ano) + "");
		trocas.put("valorfevereiro", getValor(2, aluno, ano) + "");
		trocas.put("valormarco", getValor(3, aluno, ano) + "");

		// Caso especifico: Manuela Marafigo (id 66251) -- nao vamos mais
		// atende-la, nao havera renovacao. Zera os valores (pra nao parecer
		// que ainda estamos cobrando) e troca o aviso pela mensagem de que
		// nao conseguiremos atende-la.
		if (aluno.getId() != null && aluno.getId() == 66251L) {
			trocas.put("valorjaneiro", "---");
			trocas.put("valorfevereiro", "---");
			trocas.put("valormarco", "---");
			trocas.put("avisoescola",
					"Infelizmente não conseguiremos mais atendê-la, portanto não haverá renovação do contrato.");
		}

		String nomeAluno = aluno.getNomeAluno();
		if (aluno.getIrmao1() != null) {
			nomeAluno += ", " + aluno.getIrmao1().getNomeAluno();
		}
		if (aluno.getIrmao2() != null) {
			nomeAluno += ", " + aluno.getIrmao2().getNomeAluno();
		}
		if (aluno.getIrmao3() != null) {
			nomeAluno += ", " + aluno.getIrmao3().getNomeAluno();
		}
		if (aluno.getIrmao4() != null) {
			nomeAluno += ", " + aluno.getIrmao4().getNomeAluno();
		}
		String enderecocrianca = aluno.getEnderecoAluno();

		trocas.put("enderecocrianca", enderecocrianca);

		trocas.put("#TRANSPORTADORUA", contrato.getEndereco() + ", " + contrato.getBairro());
		trocas.put("#TRANSPORTADOESCOLA", aluno.getEscola().getName());
		trocas.put("#escola", aluno.getEscola().getName());

		if (aniversario != null) {
			trocas.put("#nascimento", aniversario);
		} else {
			trocas.put("#nascimento", "");
		}
		trocas.put("#CONTRATANTERUA", contrato.getEndereco() + ", " + contrato.getBairro());
		if (anoNascimento > 0) {
			trocas.put("#idade", (ano - anoNascimento - 1) + "");
		} else {
			trocas.put("#idade", "");
		}
		trocas.put("BAIRROESCOLA", aluno.getEscola().getBairro());
		trocas.put("SERIEALUNO", aluno.getSerie().getName());
		trocas.put("NOMERESPONSAVEL", contrato.getNomeResponsavel());
		trocas.put("PAIRESPONSAVEL", contrato.getNomePaiResponsavel());
		trocas.put("MAERESPONSAVEL", contrato.getNomeMaeResponsavel());
		trocas.put("cpfresponsavel", contrato.getCpfResponsavel());
		trocas.put("#RG", contrato.getRgResponsavel());
		trocas.put("naturalidadealuno", "");
		trocas.put("nascimentoresponsavel", " ");
		trocas.put("estadocivil", " ");
		trocas.put("nomeconjugue", " ");
		trocas.put("enderecoresponsavel", contrato.getEndereco());
		trocas.put("cepresponsavel", contrato.getCep());
		trocas.put("cidaderesponsavel", contrato.getCidade());
		trocas.put("cidaderesp", contrato.getCidade());
		trocas.put("#numero", " ");
		trocas.put("#bairro", contrato.getBairro());
		trocas.put("#email1", aluno.getContatoEmail1());
		trocas.put("#email2", aluno.getContatoEmail2());
		if (aluno.getContatoTelefone1() != null) {
			trocas.put("telefoneum", !aluno.getContatoTelefone1().equalsIgnoreCase("") ? aluno.getContatoTelefone1()
					: "_______________");
			trocas.put("contatoum",
					!aluno.getContatoNome1().equalsIgnoreCase("") ? aluno.getContatoNome1() : "____________");
		} else {
			trocas.put("telefoneum", "_______________");
			trocas.put("contatoum", "____________");
		}
		if (aluno.getContatoTelefone2() != null) {
			trocas.put("telefonedois", !aluno.getContatoTelefone2().equalsIgnoreCase("") ? aluno.getContatoTelefone2()
					: "_______________");
			trocas.put("contatodois",
					!aluno.getContatoNome2().equalsIgnoreCase("") ? aluno.getContatoNome2() : "____________");
		} else {
			trocas.put("telefonedois", "_______________");
			trocas.put("contatodois", "____________");
		}
		if (aluno.getContatoTelefone3() != null) {
			trocas.put("telefonetres", !aluno.getContatoTelefone3().equalsIgnoreCase("") ? aluno.getContatoTelefone3()
					: "_______________");
			trocas.put("contatotres",
					!aluno.getContatoNome3().equalsIgnoreCase("") ? aluno.getContatoNome3() : "____________");
		} else {
			trocas.put("telefonetres", "_______________");
			trocas.put("contatotres", "____________");
		}
		if (aluno.getContatoTelefone4() != null) {
			trocas.put("telefonequatro", !aluno.getContatoTelefone4().equalsIgnoreCase("") ? aluno.getContatoTelefone4()
					: "_______________");
			trocas.put("contatoquatro",
					!aluno.getContatoNome4().equalsIgnoreCase("") ? aluno.getContatoNome4() : "____________");
		} else {
			trocas.put("telefonequatro", "_______________");
			trocas.put("contatoquatro", "____________");
		}
		if (aluno.getContatoTelefone5() != null) {
			trocas.put("telefonecinco", !aluno.getContatoTelefone5().equalsIgnoreCase("") ? aluno.getContatoTelefone5()
					: "_______________");
			trocas.put("contatocinco",
					!aluno.getContatoNome5().equalsIgnoreCase("") ? aluno.getContatoNome5() : "____________");

			trocas.put("contatoseis",
					!aluno.getContatoNome5().equalsIgnoreCase("") ? aluno.getContatoNome5() : "____________");
		} else {
			trocas.put("telefonecinco", "_______________");
			trocas.put("contatocinco", "____________");

			trocas.put("contatoseis", "____________");
		}

		trocas.put("#NOMEALUNO", nomeAluno);

		String periodo1 = "";
		if (aluno.getPeriodo().equals(PerioddoEnum.INTEGRAL) || aluno.getPeriodo().equals(PerioddoEnum.MANHA)) {
			periodo1 = "06:30";
		} else {
			periodo1 = "11:30";
		}
		String periodo2 = "";
		if (aluno.getPeriodo().equals(PerioddoEnum.INTEGRAL) || aluno.getPeriodo().equals(PerioddoEnum.TARDE)) {
			periodo2 = "19:30";
		} else {
			periodo2 = "13:30";
		}

		trocas.put("#DADOSGERAISHORARIO1", periodo1);
		trocas.put("#DADOSGERAISHORARIO2", periodo2);
		trocas.put("#DADOSGERAISMES1", getMesInicioPagamento(aluno, contrato));
		trocas.put("#DADOSGERAISMES2", "Dezembro");
		trocas.put("#DADOSGERAISPARCELAS", contrato.getNumeroParcelas() + "");
		// BigDecimal valorTotal = (new
		// BigDecimal(contrato.getValorTotal())).multiply(((new
		// BigDecimal(contrato.getParcelas()))));
		// trocas.put("#DADOSGERAISTOTAL", valorTotal.toString());
		trocas.put("#DADOSGERAISTOTAL", String.valueOf(valorTotal(aluno))); // TODO
																			// ver
		// contrato.setValorTotal(contrato.getValorTotal().replace(",", "."));
		trocas.put("#DADOSGERAISTOTALEXTENSO", cw.write(new BigDecimal(valorTotal(aluno))));
		trocas.put("#DADOSGERAISQTADEPARCELAS", contrato.getNumeroParcelas() + "");
		trocas.put("#DADOSGERAISEXTENSOPARCELA", cw.write(new BigDecimal(contrato.getValorMensal())));
		trocas.put("#DADOSGERAISPARCELA", contrato.getValorMensal() + "");/// valor
																			/// da
																			/// parcela

		String idaEVolta = "CLAUSULA 6ª – O CONTRATANTE compromete-se a deixar o TRANSPORTADO pronto e aguardando pelo CONTRATADO no endereço e hora combinada, ou seja, na rua  #CONTRATANTERUA   as #DADOSGERAISHORARIO1,  não tolerando qualquer tipo de atraso ou mudança de endereço.";
		String ida = "CLAUSULA 6ª - O CONTRATADO SO SE RESPONSABILIZARA PELO TRANSPORTE DE IDA PARA A ESCOLA, O TRANSPORTE DE VOLTA DA ESCOLA È DE RESPONSABILIDADE DO CONTRATANTE.";
		String volta = "CLAUSULA 6ªB – O CONTRATADO SO SE RESPONSABILIZARA PELO TRANSPORTE DE VOLTA DA ESCOLA, O TRANSPORTE DE IDA PARA A ESCOLA È DE RESPONSABILIDADE DO CONTRATANTE.";

		switch (aluno.getIdaVolta()) {
		case 0:
			trocas.put("#TIPOCONTRATO", idaEVolta);
			break;

		case 1:
			trocas.put("#TIPOCONTRATO", ida);
			break;

		case 2:
			trocas.put("#TIPOCONTRATO", volta);
			break;

		default:
			trocas.put("#TIPOCONTRATO", idaEVolta);
			break;
		}

		return trocas;
	}

	private double getValor(int mesMatricula, Aluno aluno2, int anoRematricula) {
		double valor = tabelaPrecoService.getValor(mesMatricula, aluno2, anoRematricula);
		return valor;
	}

	private String getMesInicioPagamento(Aluno aluno2, ContratoAluno contrato) {
		String mes = "Janeiro";
		if (contrato != null && contrato.getNumeroParcelas() != null) {

			switch (contrato.getNumeroParcelas()) {
			case 12:
				break;

			case 11:
				mes = "Fevereiro";
				break;

			case 10:
				mes = "Março";
				break;

			case 9:
				mes = "Abril";
				break;

			case 8:
				mes = "Maio";
				break;

			case 7:
				mes = "Junho";
				break;

			case 6:
				mes = "Julho";
				break;

			case 5:
				mes = "Agosto";
				break;

			case 4:
				mes = "Setembro";
				break;

			case 3:
				mes = "Outubro";
				break;

			case 2:
				mes = "Novembro";
				break;

			case 1:
				mes = "Dezembro";
				break;

			default:
				break;
			}
		}
		return mes;
	}

	public void onRowSelect(SelectEvent event) {
		Aluno al = (Aluno) event.getObject();
		FacesMessage msg = new FacesMessage("Car Selected");
		FacesContext.getCurrentInstance().addMessage(null, msg);
	}

	public void onRowUnselect(UnselectEvent event) {
		Aluno al = (Aluno) event.getObject();
		FacesMessage msg = new FacesMessage("Car Unselected");
		FacesContext.getCurrentInstance().addMessage(null, msg);
	}

	public boolean isAlunoSelecionado() {
		if (aluno == null) {
			return false;
		}
		return aluno.getId() != null ? true : false;
	}

	public StreamedContent imprimirNegativoDebito(Aluno aluno) throws IOException {
		String nomeArquivo = "";
		if (aluno != null && aluno.getId() != null) {
			nomeArquivo = aluno.getId() + "f";
			ImpressoesUtils.imprimirInformacoesAluno(aluno, "modeloNegativoDebito2017.docx",
					montarAtestadoNegativoDebito(aluno), nomeArquivo);

			nomeArquivo += ".doc";
		} else {
			nomeArquivo = "modeloNegativoDebito2017.docx";
		}

		String caminho = FacesContext.getCurrentInstance().getExternalContext().getRealPath("/") + File.separator
				+ nomeArquivo;
		InputStream stream = new FileInputStream(caminho);
		return FileDownload.getContentDoc(stream, nomeArquivo);
	}

	public StreamedContent imprimirNegativoDebito() throws IOException {
		return imprimirNegativoDebito(aluno);
	}

	public StreamedContent imprimirContrato(Aluno aluno, ContratoAluno contrato) throws IOException {
		String nomeArquivo = "";
		if (aluno != null && aluno.getId() != null) {
			nomeArquivo = aluno.getId() + contrato.getNomeResponsavel() + "g";
			ImpressoesUtils.imprimirInformacoesAluno(aluno, "MODELO1-2.docx", montarContrato(aluno, contrato),
					nomeArquivo);
			nomeArquivo += ".doc";
		} else {
			nomeArquivo = "MODELO1-1.doc";
		}

		String caminho = FacesContext.getCurrentInstance().getExternalContext().getRealPath("/") + File.separator
				+ nomeArquivo;
		InputStream stream = new FileInputStream(caminho);
		return FileDownload.getContentDoc(stream, nomeArquivo);
	}

	public StreamedContent imprimirFichaRematricula(Aluno aluno, ContratoAluno contrato) throws IOException {
		String nomeArquivo = gerarFichaRematricula(aluno, contrato);
		String caminho = FacesContext.getCurrentInstance().getExternalContext().getRealPath("/") + File.separator
				+ nomeArquivo;
		InputStream stream = new FileInputStream(caminho);
		return FileDownload.getContentDoc(stream, nomeArquivo);
	}

	public String gerarFichaRematricula(Aluno aluno, ContratoAluno contrato) throws IOException {
		String nomeArquivo = "";
		CompactadorZip.createDir(FacesContext.getCurrentInstance().getExternalContext().getRealPath("/")
				+ File.separator + configuracaoService.getConfiguracao().getAnoLetivo());
		if (aluno != null && aluno.getId() != null) {
			// remove acentos do nome usado no arquivo (nao do conteudo do documento) --
			// nomes acentuados no entry name do zip ficam com encoding ambiguo e o
			// extrator nativo do Windows descarta esses arquivos silenciosamente.
			String nomeResponsavelSeguro = contrato.getNomeResponsavel() == null ? ""
					: java.text.Normalizer.normalize(contrato.getNomeResponsavel(), java.text.Normalizer.Form.NFD)
							.replaceAll("\\p{M}", "").replaceAll("[\\\\/:*?\"<>|]", " ").trim();
			// aluno.getCodigo() nao e unico por crianca (irmaos podem compartilhar o
			// mesmo codigo), entao incluimos o id do aluno pra garantir que o arquivo
			// de um irmao nao sobrescreva o do outro.
			nomeArquivo = configuracaoService.getConfiguracao().getAnoLetivo() + File.separator + aluno.getCodigo()
					+ "-" + aluno.getId() + nomeResponsavelSeguro + "R";
			ImpressoesUtils.imprimirInformacoesAluno(aluno, "modeloRematricula.docx",
					montarContratoRematricula(aluno, contrato), nomeArquivo);
			nomeArquivo += ".doc";
		} else {
			nomeArquivo = "modeloRematricula.docx";
		}

		return nomeArquivo;
	}

	public StreamedContent imprimirContrato() throws IOException {
		return imprimirContrato(aluno, aluno.getContratoVigente());
	}

	public StreamedContent imprimirFichaRematricula() throws IOException {
		return imprimirFichaRematricula(aluno, aluno.getContratoVigente());
	}

	public List<org.escolar.model.Boleto> getBoletosParaPagar(Aluno aluno) {
		List<org.escolar.model.Boleto> boletosParaPagar = new ArrayList<>();
		if (aluno.getContratosVigentes() != null) {
			for (ContratoAluno contrato : aluno.getContratosVigentes()) {
				if (contrato.getBoletos() != null) {
					for (org.escolar.model.Boleto b : contrato.getBoletos()) {
						if ((!Verificador.getStatusEnum(b).equals(StatusBoletoEnum.PAGO))
								&& !(Verificador.getStatusEnum(b).equals(StatusBoletoEnum.CANCELADO))) {
							boletosParaPagar.add(b);
						}
					}
				}
			}
		}

		return boletosParaPagar;
	}

	public List<org.escolar.model.Boleto> getBoletosParaPagar(List<org.escolar.model.Boleto> boletos) {
		List<org.escolar.model.Boleto> boletosParaPagar = new ArrayList<>();
		if (aluno.getBoletos() != null) {
			for (org.escolar.model.Boleto b : boletos) {
				if ((!Verificador.getStatusEnum(b).equals(StatusBoletoEnum.PAGO))
						&& !(Verificador.getStatusEnum(b).equals(StatusBoletoEnum.CANCELADO))) {
					boletosParaPagar.add(b);
				}
			}

		}
		return boletosParaPagar;
	}

	public StreamedContent imprimirAtestadoVaga(Aluno aluno) throws IOException {
		String nomeArquivo = "";
		if (aluno != null && aluno.getId() != null) {
			nomeArquivo = aluno.getId() + "h";
			ImpressoesUtils.imprimirInformacoesAluno(aluno, "modeloAtestadoVaga2017.docx", montarAtestadoVaga(aluno),
					nomeArquivo);
			nomeArquivo += ".doc";
		} else {
			nomeArquivo = "modeloAtestadoVaga2017.docx";
		}

		String caminho = FacesContext.getCurrentInstance().getExternalContext().getRealPath("/") + File.separator
				+ nomeArquivo;
		InputStream stream = new FileInputStream(caminho);
		return FileDownload.getContentDoc(stream, nomeArquivo);
	}

	public StreamedContent imprimirAtestadoVaga() throws IOException {
		return imprimirAtestadoVaga(aluno);
	}

	public List<Aluno> getAlunos() {

		return alunoService.findAll();
	}

	public String salvar() {
		alunoService.save(aluno, aluno.getContratoVigente());
		Util.removeAtributoSessao("aluno");
		if (getLoggedUser().getTipoMembro().equals(TipoMembro.FINANCEIRO)) {
			return "indexFinanceiro";
		}
		return "index";
	}
	
	public void salvarObservacao(ContratoAluno contrato) {
		alunoService.saveComentario(contrato);

	//	Util.addAtributoSessao("contrato", contrato);
	//	Util.addAtributoSessao("aluno", contrato.getAluno());
	//	this.aluno = contrato.getAluno();

	}

	public void salvar(ContratoAluno contrato) {
		contrato = alunoService.saveContrato(contrato);

		Util.addAtributoSessao("contrato", contrato);
		Util.addAtributoSessao("aluno", contrato.getAluno());
		this.aluno = contrato.getAluno();
	}
	
	public void salvarNumeroCasa(ContratoAluno contrato) {
		alunoService.saveNumeroCasa(contrato);
	}
	
	public void salvarCPFcontrato(ContratoAluno contrato) {
		alunoService.saveCPF(contrato);
	}

	public String voltar() {
		if (getLoggedUser().getTipoMembro().equals(TipoMembro.FINANCEIRO)) {
			return "indexFinanceiro";
		}
		return "index";
	}

	public String voltarDash() {
		return "dashboard";
	}

	public String editar(Long idprof) {
		aluno = alunoService.findById(idprof);
		Util.addAtributoSessao("aluno", aluno);
		return "cadastrar";
	}

	public String visualizar(Aluno aluno) {
		aluno = alunoService.findById(aluno.getId());
		Util.addAtributoSessao("aluno", aluno);

		return "cadastrar";
	}

	public String editar() {
		return editar(aluno.getId());
	}

	public String remover(Long idTurma) {
		aluno = alunoService.findById(idTurma);
		Util.addAtributoSessao("aluno", aluno);
		/*
		 * alunoService.remover(idTurma); if
		 * (getLoggedUser().getTipoMembro().equals(TipoMembro.FINANCEIRO)) {
		 * return "indexFinanceiro"; }
		 */
		return "remover";
	}

	public void removerBoleto(Long idBoleto) {
		org.escolar.model.Boleto b = alunoService.findBoletoById(idBoleto);
		for (ContratoAluno contrato : aluno.getContratos()) {
			for (org.escolar.model.Boleto bol : contrato.getBoletos()) {
				if (bol.getId().equals(b.getId())) {
					bol.setCancelado(true);
					bol.setValorPago((double) 0);
				}
			}

		}
		// alunoService.removerBoleto(idBoleto);
	}

	public String removerAluno() {
		for (org.escolar.model.Boleto b : aluno.getBoletos()) {
			if (b.getCancelado() == null || !b.getCancelado().booleanValue()) {
				b.setManterAposRemovido(true);
			}
		}
		alunoService.remover(aluno);
		Util.removeAtributoSessao("aluno");
		if (getLoggedUser().getTipoMembro().equals(TipoMembro.FINANCEIRO)) {
			return "indexFinanceiro";
		}
		return "index";
	}

	public String restaurar(Long idTurma) {
		alunoService.restaurar(idTurma);
		if (getLoggedUser().getTipoMembro().equals(TipoMembro.FINANCEIRO)) {
			return "indexFinanceiro";
		}
		return "index";
	}

	public String restaurarCancelado(Long id) {
		alunoService.rematricularCancelado(id);
		return "ok";
	}

	public String restaurarCancelado() {
		return restaurarCancelado(aluno.getId());
	}

	public String adicionarNovo() {
		return "cadastrar";
	}

	public void adicionarIrmao() {
		if (!isIrmao1()) {
			setIrmao1(true);
			aluno.setIrmao1(new Aluno());
		} else if (!isIrmao2()) {
			setIrmao2(true);
			aluno.setIrmao2(new Aluno());
		} else if (!isIrmao3()) {
			setIrmao3(true);
			aluno.setIrmao3(new Aluno());
		} else if (!isIrmao4()) {
			setIrmao4(true);
			aluno.setIrmao4(new Aluno());
		}
	}
	
	public String juntarIrmaos() {
		alunoService.juntar(aluno,codIrmao);
		salvar();
		return "index";
	}

	public String removerIrmao() {
		alunoService.separar(aluno);
		aluno.setRemocaoIrmao(true);
		salvar();
		return "index";
	}

	public void removerHistorico(long idHistorico) {
		alunoService.removerHistorico(idHistorico);
	}

	public String cadastrarNovo() {
		return "exibirAluno";
	}

	public Aluno getAluno() {
		return aluno;
	}

	public void setAluno(Aluno aluno) {
		this.aluno = aluno;
	}

	public DisciplinaEnum getDisciplinaSel() {
		return disciplinaSel;
	}

	public void setDisciplinaSel(DisciplinaEnum disciplinaSel) {
		this.disciplinaSel = disciplinaSel;
	}

	public BimestreEnum getBimestreSel() {
		return bimestreSel;
	}

	public void setBimestreSel(BimestreEnum bimestreSel) {
		this.bimestreSel = bimestreSel;
	}

	public boolean isIrmao1() {
		return irmao1;
	}

	public void setIrmao1(boolean irmao1) {
		this.irmao1 = irmao1;
	}

	public boolean isIrmao2() {
		return irmao2;
	}

	public void setIrmao2(boolean irmao2) {
		this.irmao2 = irmao2;
	}

	public boolean isIrmao3() {
		return irmao3;
	}

	public void setIrmao3(boolean irmao3) {
		this.irmao3 = irmao3;
	}

	public boolean isIrmao4() {
		return irmao4;
	}

	public void setIrmao4(boolean irmao4) {
		this.irmao4 = irmao4;
	}

	public StreamedContent downloadBoleto(org.escolar.model.Boleto boleto) {
		try {

			Calendar c = Calendar.getInstance();
			c.setTime(boleto.getVencimento());
			CNAB240_SICOOB cnab = new CNAB240_SICOOB(1);
			String nomeArquivo = aluno.getCodigo() + c.get(Calendar.MONTH) + ".pdf";

			Pagador pagador = new Pagador();
			pagador.setBairro(aluno.getContratoVigente().getBairro());
			pagador.setCep(aluno.getContratoVigente().getCep());
			pagador.setCidade(aluno.getContratoVigente().getCidade() != null ? aluno.getContratoVigente().getCidade()
					: "PALHOCA");
			pagador.setCpfCNPJ(aluno.getContratoVigente().getCpfResponsavel());
			pagador.setEndereco(aluno.getContratoVigente().getEndereco());
			pagador.setNome(aluno.getContratoVigente().getNomeResponsavel());
			pagador.setNossoNumero(boleto.getNossoNumero() + "");
			pagador.setUF("SC");
			List<Boleto> boletos = new ArrayList<>();
			Boleto b = new Boleto();
			b.setEmissao(boleto.getEmissao());
			b.setId(boleto.getId());
			b.setNossoNumero(String.valueOf(boleto.getNossoNumero()));
			b.setValorNominal(boleto.getValorNominal());
			b.setVencimento(boleto.getVencimento());
			boletos.add(b);
			pagador.setBoletos(boletos);

			byte[] pdf = cnab.getBoletoPDF(pagador);

			OfficePDFUtil.geraPDF(nomeArquivo, pdf);

			String temp = System.getProperty("java.io.tmpdir");
			String caminho = temp + File.separator + nomeArquivo;

			InputStream stream;
			stream = new FileInputStream(caminho);
			return FileDownload.getContentDoc(stream, nomeArquivo);
		} catch (FileNotFoundException e) {
			// TODO Auto-generated catch block
			e.printStackTrace();
		}
		return null;
	}

	public void gerarBoletoModel() {
		alunoService.gerarBoletos();
	}

	public void gerarNFSe() {
		gerarNFSe(aluno);
	}

	/** Substitui o antigo fluxo via upload de XML pra prefeitura: emite pelo Sistema
	 * Nacional de NFS-e (sefin.nfse.gov.br) o(s) boleto(s) pago(s) no mes atual do
	 * aluno, em TODOS os contratos nao-cancelados (nao so o "vigente" -- um aluno
	 * pode ter mais de um contrato ativo no mesmo ano). */
	public void gerarNFSe(Aluno aluno) {
		aluno = alunoService.findById(aluno.getId());
		List<org.escolar.model.Boleto> boletosPagosMesAtual = getBoletosPagosMesAtualTodosContratos(aluno);
		if (boletosPagosMesAtual.isEmpty()) {
			FacesContext.getCurrentInstance().addMessage(null, new FacesMessage(FacesMessage.SEVERITY_ERROR, "Info",
					"NÃO GEROU A NOTA " + aluno.getNomeAluno() + " — nenhum boleto pago no mes atual encontrado"));
			return;
		}
		for (org.escolar.model.Boleto boleto : boletosPagosMesAtual) {
			emitirNFSeNacional(boleto);
		}
	}

	/** Procura em TODOS os contratos nao-cancelados do aluno TODOS os boletos pagos
	 * no mes atual (pode ter mais de um, ex: pagou atrasado + o atual). */
	private List<org.escolar.model.Boleto> getBoletosPagosMesAtualTodosContratos(Aluno aluno) {
		List<org.escolar.model.Boleto> encontrados = new ArrayList<>();
		Calendar inicioMes = Calendar.getInstance();
		inicioMes.set(Calendar.DAY_OF_MONTH, 1);
		inicioMes.set(Calendar.HOUR_OF_DAY, 0);
		inicioMes.set(Calendar.MINUTE, 0);
		inicioMes.set(Calendar.SECOND, 0);
		inicioMes.set(Calendar.MILLISECOND, 0);

		Calendar fimMes = Calendar.getInstance();
		fimMes.set(Calendar.DAY_OF_MONTH, fimMes.getActualMaximum(Calendar.DAY_OF_MONTH));
		fimMes.set(Calendar.HOUR_OF_DAY, 23);
		fimMes.set(Calendar.MINUTE, 59);
		fimMes.set(Calendar.SECOND, 59);
		fimMes.set(Calendar.MILLISECOND, 999);

		if (aluno.getContratos() != null) {
			for (ContratoAluno contrato : aluno.getContratos()) {
				if (contrato.getCancelado() != null && contrato.getCancelado()) {
					continue;
				}
				if (contrato.getBoletos() == null) {
					continue;
				}
				for (org.escolar.model.Boleto b : contrato.getBoletos()) {
					if (b.getDataPagamento() == null) {
						continue;
					}
					if (b.getDataPagamento().before(inicioMes.getTime())
							|| b.getDataPagamento().after(fimMes.getTime())) {
						continue;
					}
					encontrados.add(b);
				}
			}
		}
		return encontrados;
	}

	public void perdoarDivida(org.escolar.model.Boleto boleto) {
		try {

			boleto.setDividaPerdoada(true);
			financeiroService.save(boleto);
			FacesContext.getCurrentInstance().addMessage(null,
					new FacesMessage(FacesMessage.SEVERITY_INFO, "Info", "Divida foi perdoada"));

		} catch (Exception e) {
			e.printStackTrace();
			FacesContext.getCurrentInstance().addMessage(null,
					new FacesMessage(FacesMessage.SEVERITY_ERROR, "Info", "Erro ao perdoar"));
		}
	}

	private NFSeDTO getNFSeDTO(Aluno aluno) {
		try {
			ContratoAluno contrato = aluno.getContratoVigente(configuracao.getAnoLetivo());
			org.escolar.model.Boleto boletoMesAtual = getBoletoMesAtual(contrato);
			String valor = String.valueOf(boletoMesAtual.getValorNominal() - 20);
			valor = valor.replace(".0", ",00");

			NF nf = new NF();
			nf.setValor_total(valor);
			PrestadorNFS prestador = new PrestadorNFS();

			TomadorNFS tomador = new TomadorNFS();
			tomador.setCpfcnpj(contrato.getCpfResponsavel());
			tomador.setBairro(contrato.getBairro());
			tomador.setCep(contrato.getCep().replaceAll("-", "").replaceAll(" ", ""));
			/* tomador.setCidade(contrato.getCidade()); */
			tomador.setCidade("8233");
			tomador.setEmail(aluno.getContatoEmail1());
			tomador.setNome_razao_social(contrato.getNomeResponsavel());
			tomador.setLogradouro(contrato.getEndereco());

			ListaItensNFS listaItem = new ListaItensNFS();
			listaItem.setValor_tributavel(valor);
			listaItem.setUnidade_valor_unitario(valor);
			ItemNFS item = new ItemNFS();
			item.setLista(listaItem);
			NFSeDTO nfs = new NFSeDTO();

			nfs.setPrestador(prestador);
			nfs.setTomador(tomador);
			nfs.setNf(nf);
			nfs.setItens(item);

			nfs.setTeste(null);

			return nfs;
		} catch (Exception e) {
			// TODO Auto-generated catch block
			e.printStackTrace();
			return null;
		}
	}

	private static void aceptallSSL() {
		// Create a trust manager that does not validate certificate chains
		TrustManager[] trustAllCerts = new TrustManager[] { new X509TrustManager() {

			@Override
			public java.security.cert.X509Certificate[] getAcceptedIssuers() {
				return new X509Certificate[0];
			}

			@Override
			public void checkClientTrusted(X509Certificate[] chain, String authType) throws CertificateException {
				// TODO Auto-generated method stub

			}

			@Override
			public void checkServerTrusted(X509Certificate[] chain, String authType) throws CertificateException {
				// TODO Auto-generated method stub

			}

		} };

		// Install the all-trusting trust manager
		try {
			SSLContext sc = SSLContext.getInstance("TLS");
			sc.init(null, trustAllCerts, new java.security.SecureRandom());
			HttpsURLConnection.setDefaultSSLSocketFactory(sc.getSocketFactory());
		} catch (Exception e) {
		}
		// // Now you can access an https URL without having the certificate in
		// the
		// // truststore
		// try {
		// URL url = new URL("https://hostname/index.html");
		// } catch (MalformedURLException e) {
		// }
	}

	private CloseableHttpClient getHttpCliente() {
		try {
			TrustStrategy acceptingTrustStrategy = (cert, authType) -> true;
			SSLContext sslContext = SSLContexts.custom().loadTrustMaterial(null, acceptingTrustStrategy).build();
			SSLConnectionSocketFactory sslsf = new SSLConnectionSocketFactory(sslContext,
					NoopHostnameVerifier.INSTANCE);
			Registry<ConnectionSocketFactory> socketFactoryRegistry = RegistryBuilder.<ConnectionSocketFactory> create()
					.register("https", sslsf).register("http", new PlainConnectionSocketFactory()).build();
			BasicHttpClientConnectionManager connectionManager = new BasicHttpClientConnectionManager(
					socketFactoryRegistry);
			CloseableHttpClient httpClient = HttpClients.custom().setSSLSocketFactory(sslsf)
					.setConnectionManager(connectionManager).build();

			return httpClient;

		} catch (KeyManagementException | NoSuchAlgorithmException | KeyStoreException e) {
			// TODO Auto-generated catch block
			e.printStackTrace();
		}
		return null;
	}

	public synchronized boolean enviarNFS(String localNomeNotaGerada, String login, String senha) {
		System.out.println("ENVIANDO NOTAS FISCAIS  ........");

		aceptallSSL();

		try {
			// DefaultHttpClient httpclient = new DefaultHttpClient();
			CloseableHttpClient httpclient = getHttpCliente();
			HttpPost httppost = new HttpPost(Contants.URL);
			httppost.setHeader("Authorization",
					"Basic " + new String(java.util.Base64.getEncoder().encode((login + ":" + senha).getBytes())));
			File file = new File(localNomeNotaGerada);
			HttpEntity entity = MultipartEntityBuilder.create().addPart("f1", new FileBody(file)).build();
			httppost.setEntity(entity);

			// MultipartEntity mpEntity = new
			// MultipartEntity(HttpMultipartMode.BROWSER_COMPATIBLE);
			// ContentBody cbFile = new FileBody(file);
			// mpEntity.addPart("Content-Type", cbFile);
			// mpEntity.addPart("Authorization", new StringBody ("Basic " + new
			// String(java.util.Base64.getEncoder().encode((login+":"+senha).getBytes()))));
			// mpEntity.addPart("senha", new StringBody(senha));
			// mpEntity.addPart("cidade", new StringBody("8223"));
			// httppost.setEntity(mpEntity);
			System.out.println("executing request " + httppost.getRequestLine());
			System.out.println("Now uploading your file into uploadbox.com");
			HttpResponse response = httpclient.execute(httppost);
			String corpoResposta = EntityUtils.toString(response.getEntity(), "UTF-8");
			System.out.println(response.getStatusLine().getStatusCode());
			System.out.println(corpoResposta);

			// A prefeitura responde HTTP 200 tanto pra sucesso quanto pra rejeição --
			// os dois trazem <mensagem>, então isso sozinho não basta. Sucesso de
			// verdade sempre vem com <numero_nfse>; rejeição nunca tem esse campo.
			if (corpoResposta != null && corpoResposta.contains("<numero_nfse>")) {
				return true;
			}

			if (corpoResposta != null && corpoResposta.contains("<mensagem>")) {
				ultimoErroEnvioNFS = corpoResposta.replaceAll("<[^>]+>", " ").trim().replaceAll("\\s+", " ");
				return false;
			}

			if (response.getStatusLine().getStatusCode() >= 200 && response.getStatusLine().getStatusCode() < 300) {
				return true;
			}
		} catch (UnsupportedEncodingException e) {
			// TODO Auto-generated catch block
			e.printStackTrace();
		} catch (ClientProtocolException e) {
			// TODO Auto-generated catch block
			e.printStackTrace();
		} catch (IOException e) {
			// TODO Auto-generated catch block
			e.printStackTrace();
		}

		return false;
	}

	public org.escolar.model.Boleto getBoletoMesAtual(ContratoAluno contrato) {
		Calendar c = Calendar.getInstance();
		c.set(Calendar.DAY_OF_MONTH, c.getActualMinimum(Calendar.DAY_OF_MONTH));
		Date primeiro = c.getTime();

		Calendar c2 = Calendar.getInstance();
		c2.set(Calendar.DAY_OF_MONTH, c.getActualMaximum(Calendar.DAY_OF_MONTH));
		Date ultimo = c2.getTime();

		List<org.escolar.model.Boleto> boletos = contrato.getBoletos();
		for (org.escolar.model.Boleto b : boletos) {
			if (b.getVencimento().before(ultimo)) {
				if (b.getVencimento().after(primeiro)) {
					return b;
				}
			}
		}
		return null;
	}

	public boolean podeGerarBoleto(ContratoAluno contrato) {
		if (contrato.getBoletos() == null || contrato.getBoletos().isEmpty()) {
			return true;
		} else {
			return false;
		}
	}

	public boolean podeImprimir(ContratoAluno contrato) {
		if (contrato.getAluno() != null) {
			if (contrato.getAluno().getId() != null) {
				if (contrato.getAluno().getId() > 0) {
					return true;
				}
			}
		}

		return false;
	}

	public StreamedContent gerarBoleto() {
		try {

			CNAB240_SICOOB cnab = new CNAB240_SICOOB(1);
			/*
			 * Calendar c = Calendar.getInstance();
			 * c.setTime(boleto.getVencimento());
			 */
			String nomeArquivo = aluno.getCodigo() + aluno.getContratoVigente().getNomeResponsavel().replace(" ", "")
					+ ".pdf";

			Pagador pagador = new Pagador();
			pagador.setBairro(aluno.getContratoVigente().getBairro());
			pagador.setCep(aluno.getContratoVigente().getCep());
			pagador.setCidade(aluno.getContratoVigente().getCidade() != null ? aluno.getContratoVigente().getCidade()
					: "PALHOCA");
			pagador.setCpfCNPJ(aluno.getContratoVigente().getCpfResponsavel());
			pagador.setEndereco(aluno.getContratoVigente().getEndereco());
			pagador.setNome(aluno.getContratoVigente().getNomeResponsavel());
			pagador.setNossoNumero(aluno.getCodigo());
			pagador.setUF("SC");
			pagador.setBoletos(Formatador.getBoletosFinanceiro(getBoletosParaPagar(aluno)));

			byte[] pdf = cnab.getBoletoPDF(pagador);

			OfficePDFUtil.geraPDF(nomeArquivo, pdf);

			String temp = System.getProperty("java.io.tmpdir");
			String caminho = temp + File.separator + nomeArquivo;

			InputStream stream;
			stream = new FileInputStream(caminho);
			return FileDownload.getContentDoc(stream, nomeArquivo);
		} catch (FileNotFoundException e) {
			// TODO Auto-generated catch block
			e.printStackTrace();
		}
		return null;
	}

	public StreamedContent gerarCNB240() {
		try {
			String sequencialArquivo = configuracaoService.getSequencialArquivo() + "";
			String nomeArquivo = "CNAB240_" + aluno.getCodigo() + ".txt";
			InputStream stream = null;
			for (ContratoAluno contrato : aluno.getContratosVigentes()) {
				stream = FileUtils.gerarCNB240(sequencialArquivo, nomeArquivo, contrato);
				configuracaoService.incrementaSequencialArquivoCNAB();
			}

			return FileDownload.getContentDoc(stream, nomeArquivo);

		} catch (Exception e) {
			e.printStackTrace();
		}
		return null;
	}

	public StreamedContent gerarCNB240(ContratoAluno contrato) {
		try {
			String sequencialArquivo = configuracaoService.getSequencialArquivo() + "";
			String nomeArquivo = "CNAB240_" + aluno.getCodigo() + ".txt";

			InputStream stream = FileUtils.gerarCNB240(sequencialArquivo, nomeArquivo, contrato);
			configuracaoService.incrementaSequencialArquivoCNAB();

			return FileDownload.getContentDoc(stream, nomeArquivo);

		} catch (Exception e) {
			e.printStackTrace();
		}
		return null;
	}

	public StreamedContent gerarArquivoBaixa() {

		List<org.escolar.model.Boleto> boletosParaBaixa = financeiroService.getBoletosParaBaixa();
		String pastaTemporaria = FileUtils.getPastaTemporariaSistema().getAbsolutePath() + System.currentTimeMillis()
				+ File.separator;
		FileUtils.criarDiretorioSeNaoExiste(pastaTemporaria);
		for (org.escolar.model.Boleto boleto : boletosParaBaixa) {
			try {
				String sequencialArquivo = configuracaoService.getSequencialArquivo() + "";
				String nomeArquivo = pastaTemporaria + "CNAB240_" + boleto.getContrato().getNumero() + "_BAIXA"
						+ System.currentTimeMillis() + ".txt";

				Pagador pagador = new Pagador();

				pagador.setBairro(boleto.getContrato().getBairro());
				pagador.setCep(boleto.getContrato().getCep());
				pagador.setCidade(
						boleto.getContrato().getCidade() != null ? boleto.getContrato().getCidade() : "PALHOCA");
				pagador.setCpfCNPJ(boleto.getContrato().getCpfResponsavel());
				pagador.setEndereco(boleto.getContrato().getEndereco());
				pagador.setNome(boleto.getContrato().getNomeResponsavel());
				pagador.setNossoNumero(boleto.getContrato().getNumero());
				pagador.setUF("SC");

				pagador.setBoletos(getBoletoFinanceiro(boleto));

				CNAB240_REMESSA_SICOOB remessaCNAB240 = new CNAB240_REMESSA_SICOOB(1);
				byte[] arquivo = remessaCNAB240.geraBaixa(pagador, sequencialArquivo);

				FileUtils.escreveBinarioEmDiretorio(arquivo, new File(nomeArquivo));

				try {
					configuracaoService.incrementaSequencialArquivoCNAB();
				} catch (Exception e) {
					e.printStackTrace();
				}

			} catch (Exception e) {
				e.printStackTrace();
			}

		}
		String nomeDoZip = pastaTemporaria + "_Baixa_.zip";

		try {
			CompactadorZip.compactarParaZip(nomeDoZip, pastaTemporaria);
			byte[] arquivoZip = FileUtils.getBytesFromFile(new File(nomeDoZip));
			InputStream stream = new ByteArrayInputStream(arquivoZip);
			return FileDownload.getContentDoc(stream, "baixa.zip");

		} catch (IOException e) {
			// TODO Auto-generated catch block
			e.printStackTrace();
		}
		return null;

	}

	public ContratoAluno gerarContrato(Aluno aluno, boolean rematricula) {
		ContratoAluno contrato = new ContratoAluno();
		ContratoAluno ultimoContrato = aluno.getUltimoContrato();
		boolean temContrato = ultimoContrato != null ? true : false;

		contrato.setAluno(aluno);
		double valor = 0;
		if (rematricula) {
			contrato.setAno(configuracao.getAnoRematricula());
			valor = getValor(1, aluno, configuracao.getAnoRematricula());
		} else {
			contrato.setAno((short) configuracao.getAnoLetivo());
			valor = getValor(1, aluno, configuracao.getAnoLetivo());
		}
		contrato.setAnuidade(valor * 12);
		contrato.setValorMensal(valor);
		contrato.setNumeroParcelas(12);

		if (temContrato) {
			contrato.setBairro(ultimoContrato.getBairro());
			contrato.setCep(ultimoContrato.getCep());
			contrato.setCidade(ultimoContrato.getCidade());
			contrato.setCpfResponsavel(ultimoContrato.getCpfResponsavel());
			contrato.setDataCriacaoContrato(new Date());
			contrato.setDiaVencimento(10);
			contrato.setRgResponsavel(ultimoContrato.getRgResponsavel());
			contrato.setEndereco(ultimoContrato.getEndereco());
			contrato.setNomeMaeResponsavel(ultimoContrato.getNomeMaeResponsavel());
			contrato.setNomePaiResponsavel(ultimoContrato.getNomePaiResponsavel());
			contrato.setNumeroParcelas(ultimoContrato.getNumeroParcelas());
			contrato.setNomeResponsavel(ultimoContrato.getNomeResponsavel());
		}

		return contrato;
	}

	public StreamedContent gerarRematricula_TodosAlunos() {
		try {
			List<Aluno> todosAlunos = alunoService
					.findAlunosParaRematricula(configuracaoService.getConfiguracao().getAnoLetivo());

			String caminhoFinalPasta = FacesContext.getCurrentInstance().getExternalContext().getRealPath("/")
					+ File.separator + configuracaoService.getConfiguracao().getAnoLetivo();
			CompactadorZip.createDir(caminhoFinalPasta);

			// todosAlunos.size();
			// int i=0;i<200; i++
			for (Aluno al : todosAlunos) {
				// Aluno al = todosAlunos.get(i);
				if (al.getBairroAluno() != null) {
					// um aluno com dado ruim (ex: nome com caractere invalido pra arquivo)
					// nao pode travar a geracao de todos os outros
					try {
						String nome = gerarFichaRematricula(al, gerarContrato(al, true));
						String caminho = FacesContext.getCurrentInstance().getExternalContext().getRealPath("/")
								+ File.separator + nome;
						InputStream stream = new FileInputStream(caminho);
					} catch (Exception e) {
						System.out.println("Falha ao gerar ficha de rematricula do aluno " + al.getNomeAluno() + " (id="
								+ al.getId() + "): " + e.getMessage());
					}
				}
			}

			String arquivoSaida = FacesContext.getCurrentInstance().getExternalContext().getRealPath("/")
					+ File.separator + "escolartodasREMATRICULAS.zip";
			CompactadorZip.compactarParaZip(arquivoSaida, caminhoFinalPasta);

			InputStream stream2 = new FileInputStream(arquivoSaida);
			return FileDownload.getContentDoc(stream2, "escolartodasREMATRICULAS.zip");

		} catch (FileNotFoundException e) {
			// TODO Auto-generated catch block
			e.printStackTrace();
		} catch (IOException e) {
			// TODO Auto-generated catch block
			e.printStackTrace();
		}
		return null;

	}

	private List<Boleto> getBoletoFinanceiro(org.escolar.model.Boleto boleto) {
		List<org.aaf.financeiro.model.Boleto> boletosFinanceiro = new ArrayList<>();
		org.aaf.financeiro.model.Boleto boletoFinanceiro = new org.aaf.financeiro.model.Boleto();
		boletoFinanceiro.setEmissao(boleto.getEmissao());
		boletoFinanceiro.setId(boleto.getId());
		boletoFinanceiro.setValorNominal(boleto.getValorNominal());
		boletoFinanceiro.setVencimento(boleto.getVencimento());
		boletoFinanceiro.setNossoNumero(String.valueOf(boleto.getNossoNumero()));
		boletoFinanceiro.setDataPagamento(OfficeUtil.retornaDataSomenteNumeros(boleto.getDataPagamento()));
		boletoFinanceiro.setValorPago(boleto.getValorPago());
		boletosFinanceiro.add(boletoFinanceiro);
		return boletosFinanceiro;
	}

	public String getDescontoString(org.escolar.model.Boleto boleto) {
		return Util.formatarDouble2Decimais(Verificador.getDesconto(boleto));
	}

	public String getJurosMultaString(org.escolar.model.Boleto boleto) {
		return Util.formatarDouble2Decimais(Verificador.getJurosMulta(boleto));
	}

	public Double getValorFinal(org.escolar.model.Boleto boleto) {
		return Verificador.getValorFinal(boleto);
	}

	public String getValorFinalString(org.escolar.model.Boleto boleto) {

		return Util.formatarDouble2Decimais(getValorFinal(boleto));
	}

	public String getStatus(org.escolar.model.Boleto boleto) {
		return Verificador.getStatus(boleto);
	}

	public void sincronizarBoletosComSicoob(org.escolar.model.ContratoAluno contrato) {
		if (contrato == null || contrato.getBoletos() == null) {
			return;
		}
		int sucesso = 0;
		int erro = 0;
		for (org.escolar.model.Boleto boleto : contrato.getBoletos()) {
			if (Verificador.getStatusEnum(boleto).equals(StatusBoletoEnum.CANCELADO)) {
				continue;
			}
			Date agora = new Date();
			String status;
			try {
				status = sicoobBoletoService.consultarSituacaoBoleto(configuracao, boleto.getNossoNumero());
				sucesso++;
			} catch (Exception e) {
				e.printStackTrace();
				status = "Erro:" + e.getMessage();
				erro++;
			}
			boleto.setStatusSicoob(status);
			boleto.setDataConsultaSicoob(agora);
			financeiroService.atualizarStatusSicoob(boleto.getId(), status, agora);
		}
		FacesContext.getCurrentInstance().addMessage(null,
			new FacesMessage(FacesMessage.SEVERITY_INFO, "Sicoob", sucesso + " boleto(s) consultado(s) com sucesso, " + erro + " com erro"));
	}

	public void emitirNFSeNacional(org.escolar.model.Boleto boleto) {
		try {
			System.out.println("[NFSE] emitirNFSeNacional chamado, boleto=" + boleto.getId());
			org.escolar.model.NotaFiscal nota = notaFiscalService.findUltimaPorBoleto(boleto.getId());
			if (nota != null && "AUTORIZADA".equals(nota.getStatus())) {
				FacesContext.getCurrentInstance().addMessage(null,
						new FacesMessage(FacesMessage.SEVERITY_WARN, "Este boleto ja tem NFS-e autorizada (numero "
								+ nota.getNumero() + ")", null));
				return;
			}
			if (nota == null) {
				nota = new org.escolar.model.NotaFiscal();
				nota.setBoleto(boleto);
			}
			double valor = boleto.getValorPago() != null ? boleto.getValorPago() : boleto.getValorNominal();
			nota.setValor(valor);
			nota.setAmbiente(configuracao.getNfseAmbiente());
			nota.setOrigem("SISTEMA");
			nota.setStatus("PENDENTE");
			nota.setDataEnvio(new Date());
			Long notaId = notaFiscalService.save(nota).getId();

			org.escolar.model.ContratoAluno contrato = boleto.getContrato();
			String nomeResponsavel = contrato != null ? contrato.getNomeResponsavel() : "";
			String cpfResponsavel = contrato != null ? contrato.getCpfResponsavel() : "";
			String descricao = "Servico de transporte escolar" + (contrato != null && contrato.getAluno() != null
					? " - " + contrato.getAluno().getNomeAluno() : "");

			org.escolar.service.NFSeNacionalService.ResultadoEmissao resultado;
			try {
				resultado = nfseNacionalService.emitir(configuracao, notaId, nomeResponsavel, cpfResponsavel, valor,
						descricao);
			} catch (Exception eEmissao) {
				System.out.println("[NFSE] ERRO ao chamar sefin, boleto=" + boleto.getId() + ": " + eEmissao);
				eEmissao.printStackTrace();
				org.escolar.model.NotaFiscal notaFresca = notaFiscalService.findById(notaId);
				notaFiscalService.atualizarRejeitada(notaFresca, String.valueOf(eEmissao));
				FacesContext.getCurrentInstance().addMessage(null, new FacesMessage(FacesMessage.SEVERITY_ERROR,
						"Erro ao emitir NFS-e: " + eEmissao.getMessage(), null));
				return;
			}

			org.escolar.model.NotaFiscal notaFresca = notaFiscalService.findById(notaId);
			if (resultado.sucesso) {
				notaFiscalService.atualizarAutorizada(notaFresca, resultado.numero, resultado.chaveAcesso,
						resultado.xmlRetorno);
				System.out.println(
						"[NFSE] boleto " + boleto.getId() + " -> AUTORIZADA, chave=" + resultado.chaveAcesso);
				FacesContext.getCurrentInstance().addMessage(null,
						new FacesMessage(FacesMessage.SEVERITY_INFO, "NFS-e emitida com sucesso", null));
			} else {
				notaFiscalService.atualizarRejeitada(notaFresca, resultado.motivoRejeicao, resultado.xmlRetorno);
				System.out.println("[NFSE] boleto " + boleto.getId() + " -> REJEITADA: " + resultado.motivoRejeicao
						+ " | corpo=" + resultado.xmlRetorno);
				FacesContext.getCurrentInstance().addMessage(null, new FacesMessage(FacesMessage.SEVERITY_ERROR,
						"NFS-e rejeitada: " + resultado.motivoRejeicao, null));
			}
		} catch (Exception e) {
			System.out.println("[NFSE] ERRO INESPERADO boleto " + boleto.getId() + ": " + e);
			e.printStackTrace();
			FacesContext.getCurrentInstance().addMessage(null, new FacesMessage(FacesMessage.SEVERITY_ERROR,
					"Erro inesperado ao emitir NFS-e: " + e.getMessage(), null));
		}
	}

	public String getNFSeStatusHtml(org.escolar.model.Boleto boleto) {
		org.escolar.model.NotaFiscal nota = notaFiscalService.findUltimaPorBoleto(boleto.getId());
		if (nota == null) {
			return "<span style=\"color:#999;\">— não emitida —</span>";
		}
		String cor;
		if ("AUTORIZADA".equals(nota.getStatus())) {
			cor = "#2e7d32";
		} else if ("REJEITADA".equals(nota.getStatus())) {
			cor = "#c62828";
		} else {
			cor = "#f9a825";
		}
		String label = "AUTORIZADA".equals(nota.getStatus()) && nota.getNumero() != null ? "Nº " + nota.getNumero()
				: nota.getStatus();
		return "<span style=\"background:" + cor
				+ ";color:white;border-radius:3px;padding:1px 6px;font-size:11px;\" title=\""
				+ (nota.getMotivoRejeicao() != null ? nota.getMotivoRejeicao().replace("\"", "'") : "") + "\">"
				+ label + "</span>";
	}

	public String getSicoobStatusHtml(org.escolar.model.Boleto boleto) {
		if (boleto == null) return "";
		String statusBruto = boleto.getStatusSicoob();
		if (statusBruto == null || statusBruto.trim().isEmpty()) return "<span style='color:#aaa;font-size:11px;'>-</span>";
		// "|DECURSO" e um marcador interno (nao vem da Sicoob) indicando que a
		// baixa foi por decurso de prazo - ver SicoobBoletoService.sufixoMotivoBaixa().
		boolean decurso = statusBruto.contains("|DECURSO");
		String status = decurso ? statusBruto.substring(0, statusBruto.indexOf("|DECURSO")) : statusBruto;
		String lower = status.toLowerCase();
		String color, bg;
		if (lower.contains("liquid") || lower.contains("pago")) {
			bg = "#d4edda"; color = "#155724";
		} else if (lower.contains("baixado") || lower.contains("cancelado")) {
			bg = "#e2e3e5"; color = "#383d41";
		} else if (lower.contains("aberto") || lower.contains("vencido")) {
			bg = "#fff3cd"; color = "#856404";
		} else {
			bg = "#cce5ff"; color = "#004085";
		}
		String html = "<span style='background:" + bg + ";color:" + color + ";padding:1px 6px;border-radius:4px;font-size:11px;font-weight:bold;'>" + status + "</span>";
		if (decurso) {
			html += " <span title='Baixa por decurso de prazo' style='background:#f8d7da;color:#721c24;padding:1px 5px;border-radius:4px;font-size:10px;font-weight:bold;'>DEC</span>";
		}
		return html;
	}

	/*
	 * public String marcarLinha(Long idAluno) { String cor = ""; if (idAluno ==
	 * null) { return ""; } Aluno a = alunoService.findById(idAluno); if
	 * (!todosDadosContratoValidos(a, a.getUltimoContrato())) { cor =
	 * "marcarLinhaVermelho"; } else if (a.getRematricular() != null &&
	 * a.getRematricular()) { cor = "marcarLinhaVerde"; } else if
	 * (!cpfInvalido(a.getUltimoContrato())) { cor = "marcarLinhaAmarelo"; }
	 * else { boolean estaNaTurma = alunoService.estaEmUmaTUrma(idAluno); if
	 * (!estaNaTurma) { cor = "marcarLinha"; } } return cor; }
	 */

	public String marcarLinha(Aluno a) {
		String cor = "";
		if (a != null) {
			if (a.getRematricular() != null && a.getRematricular()) {
				cor = "marcarLinhaVerde";
			} else {
				// TODO VER
				// boolean estaNaTurma = alunoService.estaEmUmaTUrma(a.getId());
				// if (!estaNaTurma) {
				// cor = "marcarLinha";
				// }
			}
			if (a.getRemovido() != null && a.getRemovido()) {
				cor = "marcarLinhaVermelho"; 
				return cor;
			}

			if (!possuiContratoAbertoAnoAtual(a)) {
				cor = "marcarLinhaVermelho";
				return cor;
			}
		}

		return cor;
	}


	public String marcarLinhaContrato(Aluno a) {
		String cor = "";
		if (a != null) {
			StatusContratoEnum status = a.getStatusContratoAtual(configuracaoService.getConfiguracao().getAnoLetivo());
			if ( (status != null && status.equals(StatusContratoEnum.ACEITO_CONTRATO_ENVIADO))
					|| (status != null && status.equals(StatusContratoEnum.ACEITO))
					) {
				cor = "marcarLinhaAmarelo";
			}
		}

		return cor;
	}


	private boolean possuiContratoAbertoAnoAtual(Aluno aluno) {
		try {
			for (ContratoAluno contrato : aluno.getContratos()) {
				if ((contrato.getCancelado() == null || !contrato.getCancelado())
						&& contrato.getAno() == Short.parseShort(String.valueOf(configuracao.getAnoLetivo()))) {
					return true;
				}
			}
			return false;
		}catch (Exception e) {
			return true;
		}
		
	}

	public boolean isCnabEnvado() {
		if (aluno == null) {
			return false;
		}
		if (aluno.getUltimoContrato() == null) {
			return false;
		}

		if (aluno.getUltimoContrato().getCnabEnviado() == null) {
			return false;
		}

		return aluno.getUltimoContrato().getCnabEnviado();
	}

	public boolean isVerificadoOk() {
		if (aluno == null) {
			return false;
		}
		if (aluno.getVerificadoOk() == null) {
			return false;
		}
		return aluno.getVerificadoOk();
	}

	public boolean isVerificadoOk(Long idAluno) {
		Aluno a = alunoService.findById(idAluno);
		if (a == null) {
			return false;
		}
		if (a.getVerificadoOk() == null) {
			return false;
		}
		return a.getVerificadoOk();
	}

	public String enviarCnab() {
		return enviarCnab(aluno.getId());
	}

	public String removerCnabEnviado() {
		return removerCnabEnviado(aluno.getId());
	}

	private String removerCnabEnviado(Long id) {
		alunoService.removerCnabEnviado(id);
		return "ok";
	}

	private String enviarCnab(Long id) {
		alunoService.enviarCnab(id);
		return "ok";
	}

	public String verificarOk() {
		return verificarOk(aluno.getId());
	}

	public String removerVerificadoOk() {
		return removerVerificadoOk(aluno.getId());
	}

	private String removerVerificadoOk(Long id) {
		alunoService.removerVerificadoOk(id);
		return "ok";
	}

	private String verificarOk(Long id) {
		alunoService.verificadoOk(id);
		return "ok";
	}

	private boolean cpfInvalido(ContratoAluno contrato) {
		if (contrato != null) {
			return Verificador.isCPF(contrato.getCpfResponsavel());
		} else {
			return true;
		}
	}

	private boolean todosDadosContratoValidos(Aluno aluno, ContratoAluno contrato) {
		boolean todoDadosContratoValidos = true;
		if (contrato != null) {
			if (aluno.getNomeAluno() == null || aluno.getNomeAluno().equalsIgnoreCase("")) {
				todoDadosContratoValidos = false;
			} else if (aluno.getCodigo() == null || aluno.getCodigo().equalsIgnoreCase("")) {
				todoDadosContratoValidos = false;
			} else if (contrato.getNomeResponsavel() == null || contrato.getNomeResponsavel().equalsIgnoreCase("")) {
				todoDadosContratoValidos = false;
			} else if (contrato.getCpfResponsavel() == null || contrato.getCpfResponsavel().equalsIgnoreCase("")
					|| contrato.getCpfResponsavel().length() < 11 || contrato.getCpfResponsavel().length() > 11) {
				todoDadosContratoValidos = false;
			} else if (contrato.getRgResponsavel() == null || contrato.getRgResponsavel().equalsIgnoreCase("")) {
				todoDadosContratoValidos = false;
			} else if (contrato.getEndereco() == null || contrato.getEndereco().equalsIgnoreCase("")) {
				todoDadosContratoValidos = false;
			} else if (contrato.getBairro() == null || contrato.getBairro().equalsIgnoreCase("")) {
				todoDadosContratoValidos = false;
			} else if (contrato.getCep() == null || contrato.getCep().equalsIgnoreCase("")) {
				todoDadosContratoValidos = false;
			} else if (contrato.getValorMensal() == 0 || contrato.getValorMensal() > 1000
					|| contrato.getValorMensal() < 150) {
				todoDadosContratoValidos = false;
			}
		}

		return todoDadosContratoValidos;
	}

	public void gerarBoletos(ContratoAluno contrato) {
		if (CPFValidator.isCPF(contrato.getCpfResponsavel())) {
			ContratoAluno cont = alunoService.criarBoletos(contrato.getAluno(), contrato.getAno(),
					contrato.getNumeroParcelas(), contrato);
			contrato = cont;
			Util.addAtributoSessao("contrato", contrato);
			Util.addAtributoSessao("aluno", contrato.getAluno());
			this.aluno = contrato.getAluno();
		}
	}

	public StreamedContent gerarBoleto(ContratoAluno contrato) {
		try {

			CNAB240_SICOOB cnab = new CNAB240_SICOOB(1);

			String nomeArquivo = (contrato.getAluno().getCodigo()
					+ contrato.getAluno().getContratoVigente().getNomeResponsavel().replace(" ", ""))
					.replaceAll("[^a-zA-Z0-9._-]", "_") + ".pdf";

			Pagador pagador = new Pagador();
			pagador.setBairro(contrato.getBairro());
			pagador.setCep(contrato.getCep());
			pagador.setCidade(contrato.getCidade() != null ? contrato.getCidade() : "PALHOCA");
			pagador.setCpfCNPJ(contrato.getCpfResponsavel());
			pagador.setEndereco(contrato.getEndereco());
			pagador.setNome(contrato.getNomeResponsavel() + "  (" + contrato.getAluno().getNomeAluno() + ")");
			pagador.setNossoNumero(contrato.getNumero());
			pagador.setUF("SC");
			pagador.setBoletos(Formatador.getBoletosFinanceiro(getBoletosParaPagar(contrato)));

			byte[] pdf = cnab.getBoletoPDF(pagador);

			OfficePDFUtil.geraPDF(nomeArquivo, pdf);

			String temp = System.getProperty("java.io.tmpdir");
			String caminho = temp + File.separator + nomeArquivo;

			InputStream stream;
			stream = new FileInputStream(caminho);
			return FileDownload.getContentDoc(stream, nomeArquivo);
		} catch (FileNotFoundException e) {
			e.printStackTrace();
		}
		return null;
	}

	public StreamedContent imprimirContrato(ContratoAluno contrato) throws IOException {
		String nomeArquivo = "";
		if (contrato != null && contrato.getId() != null) {
			nomeArquivo = contrato.getAluno().getId() + "g";
			ImpressoesUtils.imprimirInformacoesAluno("MODELO1-2.docx", montarContrato(contrato), nomeArquivo);
			nomeArquivo += ".doc";
		} else {
			nomeArquivo = "modeloContrato2017.docx";
		}

		String caminho = FacesContext.getCurrentInstance().getExternalContext().getRealPath("/") + File.separator
				+ nomeArquivo;
		InputStream stream = new FileInputStream(caminho);
		return FileDownload.getContentDoc(stream, nomeArquivo);
	}

	public List<org.escolar.model.Boleto> getBoletosParaPagar(ContratoAluno contrato) {
		List<org.escolar.model.Boleto> boletosParaPagar = new ArrayList<>();
		if (contrato.getBoletos() != null) {
			for (org.escolar.model.Boleto b : contrato.getBoletos()) {
				if ((!Verificador.getStatusEnum(b).equals(StatusBoletoEnum.PAGO))
						&& !(Verificador.getStatusEnum(b).equals(StatusBoletoEnum.CANCELADO))) {
					boletosParaPagar.add(b);
				}
			}
		}

		return Util.inverterArray(boletosParaPagar);
	}

	public String cancelar(ContratoAluno contrato) {
		Util.addAtributoSessao("contrato", contrato);
		Util.addAtributoSessao("aluno", aluno);
		return "remover";
	}

	public String suspender(ContratoAluno contrato) {
		SuspensaoContrato suspensao = new SuspensaoContrato();
		suspensao.setAtivo(true);
		suspensao.setContrato(contrato);
		suspensao.setDataSuspensao(new Date());
		suspensao.setDescricao("Suspenso");
		enviarMensagemSuspensaoContrato(contrato);
		suspensaoContratoService.save(suspensao);
		return "";
	}

	public String removerSuspensao(ContratoAluno contrato) {
		List<SuspensaoContrato> suspensoes = suspensaoContratoService.findByParam(contrato.getId(), true);
		for (SuspensaoContrato suspensao : suspensoes) {
			suspensao.setAtivo(false);
			suspensao.setContrato(contrato);
			suspensao.setDataContratoRetornado(new Date());
			suspensao.setDescricao("voltando..");
			suspensaoContratoService.remove(suspensao);
		}

		return "";
	}

	public boolean possuiSuspensao(ContratoAluno contrato) {
		List<SuspensaoContrato> suspensoes = suspensaoContratoService.findByParam(contrato.getId(), true);
		return !suspensoes.isEmpty();
	}

	public ContratoAluno getContrato() {
		Object obj = Util.getAtributoSessao("contrato");
		ContratoAluno contrato = null;
		if (obj != null) {
			contrato = (ContratoAluno) obj;
		}
		return contrato;
	}

	public String removerContrato(ContratoAluno contrat) {

		for (org.escolar.model.Boleto b : contrat.getBoletos()) {
			if (b.getCancelado() == null || !b.getCancelado().booleanValue()) {
				b.setManterAposRemovido(true);
			}
		}

		alunoService.removerContrato(contrat);
		Aluno al = alunoService.findById(contrat.getAluno().getId());
		Util.addAtributoSessao("aluno", al);
		this.aluno = al;
		// Util.removeAtributoSessao("aluno");
		// Util.removeAtributoSessao("contrato");
		// alunoService.removerContrato(contrat);

		enviarMensagemCancelamentoContrato(contrat);
		return "ok";
	}

	public String getTituloContrato(ContratoAluno contrato) {
		if (contrato != null) {
			String cancelado = "";
			DateFormat formatador = DateFormat.getDateInstance(DateFormat.DATE_FIELD, new Locale("pt", "BR"));
			if (contrato.getCancelado() != null && contrato.getCancelado()) {
				cancelado = "            Cancelado";
				if (contrato.getDataCancelamento() != null) {
					String dataExtenso = formatador.format(contrato.getDataCancelamento());
					cancelado += " " + dataExtenso;
				}
			} else {
				if (contrato.getDataCriacaoContrato() != null) {
					cancelado = "        Ativo " + formatador.format(contrato.getDataCriacaoContrato());
				} else {
					cancelado = "        Ativo ";
				}
			}
			return " -  " + contrato.getNumero() + " -  " + cancelado + " ANO LETIVO : " + contrato.getAno();
		}
		return "";
	}

	public void importarCNAB240Sicoob() throws ParseException {
		try {
			List<Pagador> boletosImportados = CNAB240_RETORNO_SICOOB.imporCNAB240(
					Constante.LOCAL_ARMAZENAMENTO_REMESSA + "tefamel" + File.separator + "importando" + File.separator);
			importarBoletos(boletosImportados, false);

		} catch (Exception e) {

		}
		try {
			ImportadorArquivo arquivo = new ImportadorArquivo();

			List<Pagador> boletosImportados = arquivo.importarExtratoBancarioConciliacao(1);
			importarBoletos(boletosImportados, true);

		} catch (Exception e) {

		}

	}

	public void importarBoletos(List<Pagador> boletosImportados, boolean extratoBancario) throws ParseException {
		int contador = 0;
		for (Pagador pagador : boletosImportados) {
			Boleto boletoCNAB = pagador.getBoletos().get(0);
			String numeroDocumento = boletoCNAB.getNossoNumero();
			contador += 1;
			System.out.println("contador : " + contador);
			System.out.println("Documento : " + numeroDocumento);
			if (numeroDocumento != null && !numeroDocumento.equalsIgnoreCase("") && !numeroDocumento.contains("-")) {
				try {
					numeroDocumento = numeroDocumento.trim().replace(" ", "").replace("/",
							"".replace("-", "").replace(".", ""));
					if (numeroDocumento.matches("^[0-9]*$")) {
						Long numeroDocumentoLong = Long.parseLong(numeroDocumento);
						org.escolar.model.Boleto boleto = null;
						if (!extratoBancario) {
							numeroDocumentoLong -= 10000;
							boleto = financeiroService.findBoletoByID(numeroDocumentoLong);
						} else {
							String numeroDocumentoExtrato = String.valueOf(numeroDocumentoLong);
							boleto = financeiroService.findBoletoByNumeroModel(
									numeroDocumentoExtrato.substring(0, numeroDocumentoExtrato.length() - 1));
						}
						System.out.println(numeroDocumento.trim().replace(" ", ""));
						if (boleto != null) {
							if (!Verificador.getStatusEnum(boleto).equals(StatusBoletoEnum.PAGO)) {
								boleto.setValorPago(boletoCNAB.getValorPago());
								boleto.setDataPagamento(OfficeUtil.retornaData(boletoCNAB.getDataPagamento()));
								boleto.setConciliacaoPorExtrato(extratoBancario);
								financeiroService.save(boleto);
								System.out.println("YESS, BOLETO PAGO");
							}
						}
					}

				} catch (ClassCastException cce) {
					cce.printStackTrace();
				}
			}
		}
	}

	public void alterarBoleto(org.escolar.model.Boleto boleto) {
		financeiroService.alterarBoletoManualmente(boleto);
	}

	public boolean cadastroOk(Long idAluno) {
		Aluno a = alunoService.findById(idAluno);
		if (a.getContratoVigente() != null) {
			if (!Verificador.isCPF(a.getContratoVigente().getCpfResponsavel())) {
				return false;
			} else if (!todosDadosContratoValidos(a, a.getContratoVigente())) {
				return false;
			}
		} else {
			return false;
		}

		return true;
	}

	public boolean cadastroOk(Aluno a) {
		/*
		 * if (a.getContratoVigente() != null) { if
		 * (!Verificador.isCPF(a.getContratoVigente().getCpfResponsavel())) {
		 * return false; } else if (!todosDadosContratoValidos(a,
		 * a.getContratoVigente())) { return false; } } else { return false; }
		 */

		return true;
	}

	public boolean cnabEnviado(Long idAluno) {
		Aluno a = alunoService.findById(idAluno);

		if (a.getContratoVigente() != null && a.getContratoVigente().getCnabEnviado()) {
			return true;
		} else {
			return false;
		}
	}

	public boolean cnabEnviado(Aluno a) {

		/*
		 * if (a.getContratoVigente() != null &&
		 * a.getContratoVigente().getCnabEnviado()) { return true; } else {
		 * return false; }
		 */
		return false;
	}

	public List<org.escolar.model.Boleto> getBoletosParaPagarC(ContratoAluno contrato) {
		List<org.escolar.model.Boleto> boletosParaPagar = new ArrayList<>();

		if (contrato != null && contrato.getBoletos() != null) {
			for (org.escolar.model.Boleto b : contrato.getBoletos()) {
				if ((!Verificador.getStatusEnum(b).equals(StatusBoletoEnum.PAGO))
						&& !(Verificador.getStatusEnum(b).equals(StatusBoletoEnum.CANCELADO))) {
					boletosParaPagar.add(b);
				}
			}
		}

		return Util.inverterArray(boletosParaPagar);
	}

	public long getTotal() {
		return total;
	}

	public void setTotal(long total) {
		this.total = total;
	}

	public Double getValorTotal() {
		return valorTotal;
	}

	public void setValorTotal(Double valorTotal) {
		this.valorTotal = valorTotal;
	}

	public Member getLoggedUser() {
		try {

			Member user = null;
			Object principal = SecurityUtils.getSubject().getPrincipal();
			if (principal != null) {
				System.out.println("CONSTRUIU O USUARIO LOGADO !!");
				user = memberRegistration.findById((Long) principal);
			}

			return user;

		} catch (Exception ex) {
			// Logger.getLogger(MemberController.class.getSimpleName()).log(Level.WARNING,
			// null, ex);
			ex.printStackTrace();
		}

		return null;
	}

	public PromessaPagamentoBoleto getPromessaNova() {
		return promessaNova;
	}

	public void setPromessaNova(PromessaPagamentoBoleto promessaNova) {
		this.promessaNova = promessaNova;
	}
	
	public void enviarMensagemSuspensaoContrato(ContratoAluno contrato) {
		Aluno aluno = alunoService.findById(contrato.getAluno().getId());
		List<Parametro> parametros = new ArrayList<Parametro>();
		parametros.add(new Parametro("1", getNomeResponsavelDevedor(aluno, contrato.getAno())));
		parametros.add(new Parametro("2", contrato.getMesesAberto()));

		List<String> telefones = aluno.contatosWhatsValido();

		if (aluno.isJaTestousContatosWhats() != null && aluno.isJaTestousContatosWhats()) {
			for (String telefone : telefones) {
				boolean enviado = EnviadorWhats.enviarWhats("suspensao_contrato", telefone, parametros);

				if (enviado) {
					mensagemAlunoService.save(montarMensagemSuspensao(contrato,telefone));
				}
			}
		} else {

			if (telefones.get(0) != null) {
				boolean enviado = EnviadorWhats.enviarWhats("suspensao_contrato", telefones.get(0), parametros);
				aluno.setContato1WhatsValido(enviado);

				if (enviado) {
					mensagemAlunoService.save(montarMensagemSuspensao(contrato,telefones.get(0)));
				}
			}

			if (telefones.get(1) != null) {
				boolean enviado = EnviadorWhats.enviarWhats("suspensao_contrato", telefones.get(1), parametros);
				aluno.setContato2WhatsValido(enviado);

				if (enviado) {
					mensagemAlunoService.save(montarMensagemSuspensao(contrato,telefones.get(1)));
				}
			}

			if (telefones.get(2) != null) {
				boolean enviado = EnviadorWhats.enviarWhats("suspensao_contrato", telefones.get(2), parametros);
				aluno.setContato3WhatsValido(enviado);
				if (enviado) {
					mensagemAlunoService.save(montarMensagemSuspensao(contrato,telefones.get(2)));
				}
			}

			if (telefones.get(3) != null) {
				boolean enviado = EnviadorWhats.enviarWhats("suspensao_contrato", telefones.get(3), parametros);
				aluno.setContato4WhatsValido(enviado);

				if (enviado) {
					mensagemAlunoService.save(montarMensagemSuspensao(contrato,telefones.get(3)));
				}
			}

			if (telefones.get(4) != null) {
				boolean enviado = EnviadorWhats.enviarWhats("suspensao_contrato", telefones.get(4), parametros);
				aluno.setContato5WhatsValido(enviado);

				if (enviado) {
					mensagemAlunoService.save(montarMensagemSuspensao(contrato,telefones.get(4)));
				}
			}

			aluno.setJaTestousContatosWhats(true);
			alunoService.saveContado(aluno);
		}
	}
	
	public void enviarMensagemCancelamentoContrato(ContratoAluno contrato) {
		Aluno aluno = alunoService.findById(contrato.getAluno().getId());
		List<Parametro> parametros = new ArrayList<Parametro>();
		parametros.add(new Parametro("1", getNomeResponsavelDevedor(aluno,contrato.getAluno().getAnoLetivo())));
		parametros.add(new Parametro("2", contrato.getMesesAberto()));

		List<String> telefones = aluno.contatosWhatsValido();

		if (aluno.isJaTestousContatosWhats() != null && aluno.isJaTestousContatosWhats()) {
			for (String telefone : telefones) {
				boolean enviado = EnviadorWhats.enviarWhats("cancelamento_contrato", telefone, parametros);
				if (enviado) {
					mensagemAlunoService.save(montarMensagemCancelamento(contrato,telefone));
				}
			}
		} else {

			if (telefones.get(0) != null) {
				boolean enviado = EnviadorWhats.enviarWhats("cancelamento_contrato", telefones.get(0), parametros);
				aluno.setContato1WhatsValido(enviado);

				if (enviado) {
					mensagemAlunoService.save(montarMensagemCancelamento(contrato,telefones.get(0)));
				}
			}

			if (telefones.get(1) != null) {
				boolean enviado = EnviadorWhats.enviarWhats("cancelamento_contrato", telefones.get(1), parametros);
				aluno.setContato2WhatsValido(enviado);

				if (enviado) {
					mensagemAlunoService.save(montarMensagemCancelamento(contrato,telefones.get(1)));
				}
			}

			if (telefones.get(2) != null) {
				boolean enviado = EnviadorWhats.enviarWhats("cancelamento_contrato", telefones.get(2), parametros);
				aluno.setContato3WhatsValido(enviado);
				if (enviado) {
					mensagemAlunoService.save(montarMensagemCancelamento(contrato,telefones.get(2)));
				}

			}

			if (telefones.get(3) != null) {
				boolean enviado = EnviadorWhats.enviarWhats("cancelamento_contrato", telefones.get(3), parametros);
				aluno.setContato4WhatsValido(enviado);

				if (enviado) {
					mensagemAlunoService.save(montarMensagemCancelamento(contrato,telefones.get(3)));
				}
			}

			if (telefones.get(4) != null) {
				boolean enviado = EnviadorWhats.enviarWhats("cancelamento_contrato", telefones.get(4), parametros);
				aluno.setContato5WhatsValido(enviado);

				if (enviado) {
					mensagemAlunoService.save(montarMensagemCancelamento(contrato,telefones.get(4)));
				}
			}

			aluno.setJaTestousContatosWhats(true);
			alunoService.saveContado(aluno);
		}
	}

	private MensagemAluno montarMensagemCancelamento(ContratoAluno contrato, String telefone){
		MensagemAluno msg = new MensagemAluno();
		msg.setAluno(contrato.getAluno());
		msg.setAno(contrato.getAno());
		msg.setMensagem(
				"Olá {{1}}, devido ao NÃO pagamento do boleto de  {{2}} , conforme contrato que prevê o cancelamento do transporte 10 dias após o vencimento e a falta de retorno para tentar um acordo, a Tefamel transporte escolar está CANCELANDO o transporte."
				+"Lembramos que as parcelas NÃO pagas ficam sujeitas ao cadastro no sistema de proteção de credito (SPC) e protesto conforme contrato."
				+"Tefamel - Transporte Escolar Favo de Mel");
		msg.setTipo(TipoMensagem.AVISO_TRANSPORTE_SERA_CANCELADO_AMANHA);
		msg.setCanalMensagem(CanalMensagem.WHATSAPP);
		msg.setNumeroWhats(telefone);
		
		return msg;
	}
	
	private MensagemAluno montarMensagemSuspensao(ContratoAluno contrato, String telefone){
		MensagemAluno msg = new MensagemAluno();
		msg.setAluno(contrato.getAluno());
		msg.setAno(contrato.getAno());
		msg.setMensagem(
				"Olá {{1}}, devido ao NÃO pagamento do boleto de  {{2}} e conforme contrato que prevê a suspensão do transporte 10 dias após o vencimento, a Tefamel transporte escolar está suspendendo o transporte até que seja regularizado os pagamentos."
+"Lembramos que após a suspensão do contrato, fica possível o CANCELAMENTO do contrato e a vaga da criança fica disponível para outra."
+"Para evitar o cancelamento e a perda da vaga, entre em contato imediatamente para regularizar sua situação."
+"Tefamel - Transporte Escolar Favo de Mel");
		msg.setTipo(TipoMensagem.AVISO_TRANSPORTE_SERA_SUSPENSO_AMANHA);
		msg.setCanalMensagem(CanalMensagem.WHATSAPP);
		msg.setNumeroWhats(telefone);
		
		return msg;
	}
	
	
	public void getMensagens(String telefone){
		this.telefoneConversaAtual = telefone;
		MensagensWatiUtilitario mensagensWhats = new MensagensWatiUtilitario();
		List<MensagemWhatsapp> todas = mensagensWhats.getMensagens(telefone);
		if (todas == null) {
			mensagens = new ArrayList<>();
			return;
		}
		// eventos de "ticket" (chat aberto/fechado/atribuido pelo bot etc.) nao sao
		// mensagens de verdade - sem esse filtro apareciam como balões vazios na conversa
		List<MensagemWhatsapp> filtradas = new ArrayList<>();
		for (MensagemWhatsapp m : todas) {
			if (!m.isTicket()) {
				filtradas.add(m);
			}
		}
		mensagens = filtradas;
	}

	public void abrirConversa(Aluno a) {
		this.alunoConversa = a;
		String tel1 = (a != null) ? a.getContatoTelefone1() : null;
		if (tel1 != null && !tel1.trim().isEmpty()) {
			getMensagens(tel1);
		} else {
			mensagens = new ArrayList<>();
			telefoneConversaAtual = null;
		}
	}

	/**
	 * Abre a conversa a partir de uma linha da lista "Conversas recentes
	 * (WhatsApp)" do Secretaria - quando tem aluno vinculado, usa o fluxo
	 * normal (telefone cru do cadastro, com os botões de trocar contato);
	 * senão usa o telefone exatamente como veio da Wati, sem normalizar.
	 */
	public void abrirConversaRecente(Long alunoId, String telefoneWati) {
		if (alunoId != null) {
			Aluno a = alunoService.findById(alunoId);
			if (a != null) {
				abrirConversa(a);
				return;
			}
		}
		this.alunoConversa = null;
		this.telefoneConversaAtual = telefoneWati;
		MensagensWatiUtilitario mensagensWhats = new MensagensWatiUtilitario();
		List<MensagemWhatsapp> todas = mensagensWhats.getMensagensSemNormalizar(telefoneWati);
		if (todas == null) {
			mensagens = new ArrayList<>();
			return;
		}
		List<MensagemWhatsapp> filtradas = new ArrayList<>();
		for (MensagemWhatsapp m : todas) {
			if (!m.isTicket()) {
				filtradas.add(m);
			}
		}
		mensagens = filtradas;
	}

	public Aluno getAlunoConversa() {
		return alunoConversa;
	}

	public String getTelefoneConversaAtual() {
		return telefoneConversaAtual;
	}

	public List<MensagemWhatsapp> getListaMensagens(){
		return mensagens;
	}


	public String getCodIrmao() {
		return codIrmao;
	}


	public void setCodIrmao(String codIrmao) {
		this.codIrmao = codIrmao;
	}
	
}
