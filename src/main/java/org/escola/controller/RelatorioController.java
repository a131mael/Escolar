/*

 * JBoss, Home of Professional Open Source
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
package org.escola.controller;

import java.io.Serializable;
import java.text.SimpleDateFormat;
import java.util.ArrayList;
import java.util.Calendar;
import java.util.Collections;
import java.util.Comparator;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

import javax.annotation.PostConstruct;
import javax.faces.application.FacesMessage;
import javax.faces.context.FacesContext;
import javax.faces.view.ViewScoped;
import javax.inject.Inject;
import javax.inject.Named;

import org.aaf.escolar.enums.EscolaEnum;
import org.escolar.enums.CanalMensagem;
import org.escolar.enums.PerioddoEnum;
import org.escolar.enums.Serie;
import org.escolar.enums.StatusContratoEnum;
import org.escolar.enums.TipoMensagem;
import org.escolar.enums.TipoMobilidadeEnum;
import org.escolar.model.Aluno;
import org.escolar.model.Boleto;
import org.escolar.model.Carro;
import org.escolar.model.Configuracao;
import org.escolar.model.ContratoAluno;
import org.escolar.model.MensagemAluno;
import org.escolar.model.PedidoCancelamento;
import org.escolar.model.PromessaPagamentoBoleto;
import org.escolar.model.PixRecebido;
import org.escolar.service.AlunoService;
import org.escolar.service.ConfiguracaoService;
import org.escolar.service.FinanceiroService;
import org.escolar.service.MensagemAlunoService;
import org.escolar.service.PromessaPagamentoService;
import org.escolar.service.RelatorioService;
import org.escolar.service.SicoobBoletoService;
import org.escolar.service.TabelaPrecoService;
import org.escolar.util.Util;
import org.primefaces.event.SelectEvent;
import org.primefaces.model.LazyDataModel;
import org.primefaces.model.SortOrder;

import br.com.aaf.base.base.EnviadorWhats;
import br.com.aaf.base.whats.model.Parametro;

@Named
@ViewScoped
public class RelatorioController implements Serializable {

	/****/
	private static final long serialVersionUID = 1L;

	@Inject
	private RelatorioService relatorioService;

	@Inject
	private org.escolar.service.NotaFiscalService notaFiscalService;

	@Inject
	private org.escolar.service.NFSeHistoricoService nfseHistoricoService;

	@Inject
	private AlunoService alunoService;

	@Inject
	private MensagemAlunoService mensagemAlunoService;

	@Inject
	private org.escolar.service.ConversaWhatsAppRecenteService conversaWhatsAppRecenteService;

	@Inject
	private ConfiguracaoService configuracaoService;

	private Configuracao configuracao;

	@Inject
	private FinanceiroService financeiroService;
	
	@Inject
	private PromessaPagamentoService promessaPagamentoService;

	@Inject
	private SicoobBoletoService sicoobBoletoService;

	@Inject
	private org.escolar.service.DevedorService devedorService;

	private Aluno aluno;
	
	private Boleto boleto;

	private Integer anoSelecionado;
	
	private StatusContratoEnum statusContrato;
	
	private Integer mesSelecionadoRelatorio;

	private List<Aluno> devedores ;

	@PostConstruct
	private void init() {
		devedores = new ArrayList<Aluno>();
		setConfiguracao(configuracaoService.getConfiguracao());
		Object obj = Util.getAtributoSessao("aluno");
		if (obj != null) {
			setAluno((Aluno) obj);
		}
		Object obj2 = Util.getAtributoSessao("anoSelecionado");
		if (obj2 != null) {
			anoSelecionado = (Integer) obj2;
		} else {
			anoSelecionado = configuracao.getAnoLetivo();
		}
		
		Object obj3 = Util.getAtributoSessao("mesSelecionadoRelatorio");
		if (obj3 != null) {
			mesSelecionadoRelatorio = (Integer) obj3;
		} else {
			Calendar c = Calendar.getInstance();

			mesSelecionadoRelatorio = c.get(Calendar.MONTH)+1;
		}

		atualizarConversasRecentes();

	}

	private Serie maternal;
	private Serie jardimI;
	private Serie jardimII;
	private Serie pre;
	private Serie primeiro;
	private Serie segundo;
	private Serie terceiro;
	private Serie quarto;
	private Serie quinto;

	private PerioddoEnum manha;
	private PerioddoEnum tarde;
	private PerioddoEnum integral;

	private int quantidadeAtrasados;
	private int mesAtrasado;

	private int mesSelecionado = 1;

	private LazyDataModel<Aluno> lazyListDataModelQuantidade;
	private LazyDataModel<Boleto> lazyListDataModelMes;
	private LazyDataModel<Aluno> lazyListDataModelContrato;
	
	@Inject
	private TabelaPrecoService tabelaPrecoService;

	public static class ResumoMesNFSe {
		private final int mes;
		private final String nomeMes;
		private final long qtdNotas;
		private final double valorTotal;

		public ResumoMesNFSe(int mes, String nomeMes, long qtdNotas, double valorTotal) {
			this.mes = mes;
			this.nomeMes = nomeMes;
			this.qtdNotas = qtdNotas;
			this.valorTotal = valorTotal;
		}

		public int getMes() {
			return mes;
		}

		public String getNomeMes() {
			return nomeMes;
		}

		public long getQtdNotas() {
			return qtdNotas;
		}

		public double getValorTotal() {
			return valorTotal;
		}
	}

	private static final String[] NOMES_MESES = { "Janeiro", "Fevereiro", "Março", "Abril", "Maio", "Junho", "Julho",
			"Agosto", "Setembro", "Outubro", "Novembro", "Dezembro" };

	private Integer mesDetalheNFSe;

	/** Total de NFS-e autorizadas por mes do ano selecionado -- fonte unica de verdade
	 * e a tabela NotaFiscal (nao mais o antigo boleto.nfsEnviada, obsoleto desde a
	 * migracao pro Sistema Nacional de NFS-e). */
	public List<ResumoMesNFSe> getResumoNFSePorMes() {
		List<ResumoMesNFSe> resumo = new ArrayList<>();
		for (int mes = 1; mes <= 12; mes++) {
			long qtd = notaFiscalService.contarAutorizadasMesAno(mes, anoSelecionado);
			double valor = notaFiscalService.somarValorAutorizadoMesAno(mes, anoSelecionado);
			resumo.add(new ResumoMesNFSe(mes, NOMES_MESES[mes - 1], qtd, valor));
		}
		return resumo;
	}

	public double getTotalNFSeAnoSelecionado() {
		double total = 0;
		for (ResumoMesNFSe r : getResumoNFSePorMes()) {
			total += r.getValorTotal();
		}
		return total;
	}

	public void selecionarMesDetalheNFSe(int mes) {
		this.mesDetalheNFSe = mes;
	}

	public Integer getMesDetalheNFSe() {
		return mesDetalheNFSe;
	}

	public String getNomeMesDetalheNFSe() {
		return mesDetalheNFSe == null ? "" : NOMES_MESES[mesDetalheNFSe - 1];
	}

	public List<org.escolar.model.NotaFiscal> getNotasDetalheMes() {
		if (mesDetalheNFSe == null) {
			return new ArrayList<>();
		}
		return notaFiscalService.findAutorizadasMesAno(mesDetalheNFSe, anoSelecionado);
	}

	public String getNomeAlunoNota(org.escolar.model.NotaFiscal nota) {
		if (nota.getBoleto() != null && nota.getBoleto().getContrato() != null
				&& nota.getBoleto().getContrato().getAluno() != null) {
			return nota.getBoleto().getContrato().getAluno().getNomeAluno();
		}
		return nota.getNomeTomador() != null ? nota.getNomeTomador() : "";
	}

	public List<Integer> getAnosDisponiveis() {
		List<Integer> anos = new ArrayList<>();
		for (int ano = 2032; ano >= 2018; ano--) {
			anos.add(ano);
		}
		return anos;
	}

	public void importarHistoricoNFSe() {
		org.escolar.service.NFSeHistoricoService.ResultadoImportacao resultado = nfseHistoricoService
				.importarHistorico(configuracaoService.getConfiguracao());
		if (resultado.erro != null) {
			FacesContext.getCurrentInstance().addMessage(null, new FacesMessage(FacesMessage.SEVERITY_ERROR,
					"Erro ao importar historico: " + resultado.erro, null));
		} else {
			FacesContext.getCurrentInstance().addMessage(null,
					new FacesMessage(FacesMessage.SEVERITY_INFO,
							resultado.novasImportadas + " nota(s) nova(s) importada(s), "
									+ resultado.jaExistiam + " ja existia(m)",
							null));
		}
	}

	public int quantidadeIrmaos(Aluno aluno) {
		int quatidade = 1;
		if (aluno.getIrmao1() != null) {
			quatidade++;
		}
		if (aluno.getIrmao2() != null) {
			quatidade++;
		}
		if (aluno.getIrmao3() != null) {
			quatidade++;
		}

		return quatidade;
	}

	public int quantidadeCarrosIda(Aluno aluno) {
		int carros = 1;
		if (aluno.getIdaVolta() == 2) { // Soh volta
			return 0;
		} else {
			if (aluno.isTrocaIDA()) {
				carros++;
			}
			if ((aluno.isTrocaIDA2() != null && aluno.isTrocaIDA2())) {
				carros++;
			}
			if (aluno.isTrocaIDA3() != null && aluno.isTrocaIDA3()) {
				carros++;
			}
		}

		return carros;
	}

	public int quantidadeCarrosVolta(Aluno aluno) {
		int carros = 1;
		if (aluno.getIdaVolta() == 1) { // Soh Vai
			return 0;
		} else {
			if (aluno.isTrocaVolta()) {
				carros++;
			}
			if (aluno.isTrocaVolta2() != null && aluno.isTrocaVolta2()) {
				carros++;
			}
			if (aluno.isTrocaVolta3() != null && aluno.isTrocaVolta3()) {
				carros++;
			}

		}

		return carros;
	}

	public boolean leva(Aluno aluno, Carro carro) {
		try {
			if (aluno.getCarroLevaParaEscola() != null && aluno.getCarroLevaParaEscola().equals(carro)) {
				return true;
			} else if (aluno.getCarroLevaParaEscolaTroca() != null
					&& aluno.getCarroLevaParaEscolaTroca().equals(carro)) {
				return true;
			} else if (aluno.getCarroLevaParaEscolaTroca2() != null
					&& aluno.getCarroLevaParaEscolaTroca2().equals(carro)) {
				return true;
			} else if (aluno.getCarroLevaParaEscolaTroca3() != null
					&& aluno.getCarroLevaParaEscolaTroca3().equals(carro)) {
				return true;
			}

		} catch (Exception e) {
			return false;
		}
		return false;
	}

	public boolean pega(Aluno aluno, Carro carro) {
		try {
			if (aluno.getCarroPegaEscola() != null && aluno.getCarroPegaEscola().equals(carro)) {
				return true;
			} else if (aluno.getCarroPegaEscolaTroca() != null && aluno.getCarroPegaEscolaTroca().equals(carro)) {
				return true;
			} else if (aluno.getCarroPegaEscolaTroca2() != null && aluno.getCarroPegaEscolaTroca2().equals(carro)) {
				return true;
			} else if (aluno.getCarroPegaEscolaTroca3() != null && aluno.getCarroPegaEscolaTroca3().equals(carro)) {
				return true;
			}

		} catch (Exception e) {
			return false;

		}
		return false;
	}

	public double getTotalAlunos() {
		Map<String, Object> filtros = new HashMap<>();
		return relatorioService.countAlunos(filtros);
	}

	public double getTotalAlunosManha() {
		Map<String, Object> filtros = new HashMap<>();
		filtros.put("periodo", PerioddoEnum.MANHA);
		return relatorioService.countAlunos(filtros);
	}

	public double getTotalAlunosTarde() {
		Map<String, Object> filtros = new HashMap<>();
		filtros.put("periodo", PerioddoEnum.TARDE);
		return relatorioService.countAlunos(filtros);
	}

	public long getTotalAlunosIntegral() {
		Map<String, Object> filtros = new HashMap<>();
		filtros.put("periodo", PerioddoEnum.INTEGRAL);
		return relatorioService.count(filtros);
	}

	public double getTotalAlunos(Serie serie, PerioddoEnum periodo) {
		Map<String, Object> filtros = new HashMap<>();
		filtros.put("serie", getSerie(serie));
		filtros.put("periodo", getPeriodo(periodo));
		return relatorioService.countAlunos(filtros);
	}

	public int getTotalAlunos(Carro carro) {
		int quantidade = 0;
		List<Aluno> todosAlunos = alunoService.findAll();
		for (Aluno aluno : todosAlunos) {
			boolean pega = pega(aluno, carro);
			boolean leva = leva(aluno, carro);

			if (pega || leva) {
				quantidade++;
			}
		}

		return quantidade;
	}

	public double getValorTotal2(Carro carro) {
		double totalCriancasSoLeva = relatorioService.getValorTotalMensalidade(carro, TipoMobilidadeEnum.SO_VAI);
		double totalCriancasSoLevaComTrocaIda = relatorioService.getValorTotalMensalidade(carro,
				TipoMobilidadeEnum.SO_VAI_TROCA_IDA) / 2;

		double totalCriancasSoPega = relatorioService.getValorTotalMensalidade(carro, TipoMobilidadeEnum.SO_VOLTA);
		double totalCriancasSoPegaComTroca = relatorioService.getValorTotalMensalidade(carro,
				TipoMobilidadeEnum.SO_VOLTA_TROCA_VOLTA) / 2;

		double totalvaiVoltaComOutroCarro = relatorioService.getValorTotalMensalidade(carro,
				TipoMobilidadeEnum.VAI_VOLTA_IDA_CARRO_DIFERENTE);
		double totalvaiVoltaComOutroCarroComtrocaIda = relatorioService.getValorTotalMensalidade(carro,
				TipoMobilidadeEnum.VAI_VOLTA_IDA_COM_TROCA_IDA);
		double totalvaiVoltaComOutroCarroComtrocaIdaeVolta = relatorioService.getValorTotalMensalidade(carro,
				TipoMobilidadeEnum.VAI_VOLTA_IDA_COM_TROCA_IDA_E_COM_TROCA_VOLTA);
		double totalvaiVoltaComOutroCarroComtrocaVolta = relatorioService.getValorTotalMensalidade(carro,
				TipoMobilidadeEnum.VAI_VOLTA_IDA_COM_TROCA_VOLTA);

		double totalvaivoltaVaicomOutroCarro = relatorioService.getValorTotalMensalidade(carro,
				TipoMobilidadeEnum.VAI_VOLTA_VOLTA_CARRO_DIFERENTE);
		double totalvaivoltaVaicomOutrocarroTrocaIda = relatorioService.getValorTotalMensalidade(carro,
				TipoMobilidadeEnum.VAI_VOLTA_VOLTA_COM_TROCA_IDA);
		double totalvaivoltaVaicomOutrocarroTrocaIdaENaVolta = relatorioService.getValorTotalMensalidade(carro,
				TipoMobilidadeEnum.VAI_VOLTA_VOLTA_COM_TROCA_IDA_E_COM_TROCA_VOLTA);
		double totalvaivoltaVaicomOutrocarroTrocaNaVolta = relatorioService.getValorTotalMensalidade(carro,
				TipoMobilidadeEnum.VAI_VOLTA_VOLTA_COM_TROCA_VOLTA);

		// TROCA na IDA e TROCA na VOLTA carros iguais
		return totalCriancasSoLeva + totalCriancasSoLevaComTrocaIda + totalCriancasSoPega + totalCriancasSoPegaComTroca
				+ totalvaiVoltaComOutroCarro + totalvaiVoltaComOutroCarroComtrocaIda
				+ totalvaiVoltaComOutroCarroComtrocaIdaeVolta + totalvaiVoltaComOutroCarroComtrocaVolta
				+ totalvaivoltaVaicomOutroCarro + totalvaivoltaVaicomOutrocarroTrocaIda
				+ totalvaivoltaVaicomOutrocarroTrocaIdaENaVolta + totalvaivoltaVaicomOutrocarroTrocaNaVolta;
	}

	public double getValorTotal(Carro carro) {
		Double valorTotal = 0D;
		List<Aluno> todosAlunos = alunoService.findAll();
		for (Aluno aluno : todosAlunos) {
			if (aluno.getRemovido() != null && aluno.getRemovido() != null) {
				boolean pega = pega(aluno, carro);
				boolean leva = leva(aluno, carro);

				int qdadeIda = quantidadeCarrosIda(aluno);
				int qdadeVolta = quantidadeCarrosVolta(aluno);

				double valorCrianca = 0;
				if (pega || leva) {
					if (qdadeVolta == 0) { // soh vai
						if (leva) {
							valorCrianca = aluno.getContratoVigente().getValorMensal() / qdadeIda;
						}
					} else if (qdadeIda == 0) { // soh volta
						if (pega) {
							valorCrianca = (aluno.getContratoVigente().getValorMensal() - 20) / qdadeVolta;
						}
					} else { // vai e volta
						if (pega) {
							valorCrianca = ((aluno.getContratoVigente().getValorMensal() - 20) / qdadeVolta) / 2;
						}
						if (leva) {
							valorCrianca += ((aluno.getContratoVigente().getValorMensal() - 20) / qdadeIda) / 2;
						}
					}
					int quantidadeIrmaos = quantidadeIrmaos(aluno);
					if (quantidadeIrmaos > 1) {
						valorTotal += (valorCrianca / quantidadeIrmaos);

					} else {
						valorTotal += valorCrianca;
					}
				}

			}

		}
		return valorTotal;
	}

	public double getValorTotalMensalidade(Carro carro) {
		Map<String, Object> filtros = new HashMap<>();
		filtros.put("carroLevaParaEscola", carro);
		filtros.put("carroLevaParaEscolaTroca", carro);
		filtros.put("carroPegaEscola", carro);
		filtros.put("carroPegaEscolaTroca", carro);
		return relatorioService.getValor(filtros);
	}

	public double getValorTotalMensalidade() {
		Map<String, Object> filtros = new HashMap<>();
		return relatorioService.getValor(filtros);
	}

	// TODO nao pergunte =) converter para o server funcionar
	private Serie getSerie(Serie serie) {
		return serie;
	}

	// TODO nao pergunte =) converter para o server funcionar
	private PerioddoEnum getPeriodo(PerioddoEnum periodo) {
		return periodo;
	}

	public Serie getMaternal() {
		return Serie.MATERNAL;
	}

	public void setMaternal(Serie maternal) {
		this.maternal = maternal;
	}

	public Serie getJardimI() {
		return Serie.JARDIM_I;
	}

	public void setJardimI(Serie jardimI) {
		this.jardimI = jardimI;
	}

	public Serie getJardimII() {
		return Serie.JARDIM_II;
	}

	public void setJardimII(Serie jardimII) {
		this.jardimII = jardimII;
	}

	public Serie getPre() {
		return Serie.PRE;
	}

	public void setPre(Serie pre) {
		this.pre = pre;
	}

	public Serie getPrimeiro() {
		return Serie.PRIMEIRO_ANO;
	}

	public void setPrimeiro(Serie primeiro) {
		this.primeiro = primeiro;
	}

	public Serie getSegundo() {
		return Serie.SEGUNDO_ANO;
	}

	public void setSegundo(Serie segundo) {
		this.segundo = segundo;
	}

	public Serie getTerceiro() {
		return Serie.TERCEIRO_ANO;
	}

	public void setTerceiro(Serie terceiro) {
		this.terceiro = terceiro;
	}

	public Serie getQuarto() {
		return Serie.QUARTO_ANO;
	}

	public void setQuarto(Serie quarto) {
		this.quarto = quarto;
	}

	public Serie getQuinto() {
		return Serie.QUINTO_ANO;
	}

	public void setQuinto(Serie quinto) {
		this.quinto = quinto;
	}

	public PerioddoEnum getManha() {
		return PerioddoEnum.MANHA;
	}

	public void setManha(PerioddoEnum manha) {
		this.manha = manha;
	}

	public PerioddoEnum getTarde() {
		return PerioddoEnum.TARDE;
	}

	public void setTarde(PerioddoEnum tarde) {
		this.tarde = tarde;
	}

	public PerioddoEnum getIntegral() {
		return PerioddoEnum.INTEGRAL;
	}

	public void setIntegral(PerioddoEnum integral) {
		this.integral = integral;
	}

	public Configuracao getConfiguracao() {
		return configuracao;
	}

	public void setConfiguracao(Configuracao configuracao) {
		this.configuracao = configuracao;
	}

	public int getMesSelecionado() {
		return mesSelecionado;
	}

	public void setMesSelecionado(int mesSelecionado) {
		this.mesSelecionado = mesSelecionado;
	}

	public String getTotalCriancasDevendo(int mesBusca) {
		return String.valueOf(financeiroService.getQuantidadeBoletosAtrasadosPorMes(mesBusca, anoSelecionado));
	}

	public String getQuantidadeAtrasadosPorQuantidade(int quantidade) {
		return String.valueOf(financeiroService.getQuantidadeBoletosAtrasadosPorQuantidade(quantidade, anoSelecionado));
	}

	public String getQuantidadeBoletosAtrasados() {
		return String.valueOf(financeiroService.getQuantidadeBoletosAtrasados(anoSelecionado));
	}

	public String getValorTotalBoletosAtrasados() {
		return String.valueOf(financeiroService.getValorTotalAtrasado(anoSelecionado));
	}

	public String getValorBoletosAtrasadosPorMes(int mes) {

		return String.valueOf(financeiroService.getValorBoletosAtrasadosPorMes(mes, anoSelecionado));
	}

	public String rotaMes(int mes) {
		mesAtrasado = mes;
		Util.addAtributoSessao("mesAtrasado", mesAtrasado);
		Util.addAtributoSessao("anoSelecionado", anoSelecionado);
		return "listagemAlunosAtrasadosMes";
	}

	public String rotaQuantidade(int quantidade) {
		quantidadeAtrasados = quantidade;
		Util.addAtributoSessao("quantidadeAtrasados", quantidadeAtrasados);
		Util.addAtributoSessao("anoSelecionado", anoSelecionado);
		return "listagemAlunosAtrasadosQuantidade";
	}

	public String getCriancas() {
		Object obj = Util.getAtributoSessao("quantidadeAtrasados");
		if (obj != null) {
			quantidadeAtrasados = (int) obj;
		}
		Object obj2 = Util.getAtributoSessao("mesAtrasado");
		if (obj2 != null) {
			mesAtrasado = (int) obj2;
		}

		String g = quantidadeAtrasados + "";
		String w = mesAtrasado + "";
		return g + w;
	}

	public LazyDataModel<Aluno> getLazyDataModelQuantidade() {
		if (lazyListDataModelQuantidade == null) {

			lazyListDataModelQuantidade = new LazyDataModel<Aluno>() {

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

					Object obj = Util.getAtributoSessao("quantidadeAtrasados");
					if (obj != null) {
						quantidadeAtrasados = (int) obj;
					}
					filtros.put("quantidadeAtrasados", quantidadeAtrasados);
					filtros.put("anoSelecionado", anoSelecionado);

					List<Aluno> ol = financeiroService.findAlunoQuantidade(first, pageSize, orderByParam, orderParam,
							filtros);
					if (ol != null && ol.size() > 0) {
						lazyListDataModelQuantidade.setRowCount(ol.size() +1);
						return ol;
					}

					this.setRowCount(Integer.valueOf(getQuantidadeAtrasadosPorQuantidade(quantidadeAtrasados)));
					return null;
				}
			};
			lazyListDataModelQuantidade
					.setRowCount(Integer.valueOf(getQuantidadeAtrasadosPorQuantidade(quantidadeAtrasados)));
		}
		return lazyListDataModelQuantidade;
	}

	public String getNomeDevedor(int posicao) {
		Map<String, Object> filtros = new HashMap<String, Object>();
		filtros.put("quantidadeDevedores", 30);
		filtros.put("anoSelecionado", anoSelecionado);
		if (devedores == null || devedores.isEmpty()) {
			devedores = financeiroService.findMaioresDevedores(filtros);
		}
		if (devedores.size() <= posicao) {
			return "";
		}

		return devedores.get(posicao).getNomeAluno();
	}

	public String verDevedor(int posicao) {
		if (devedores == null || devedores.isEmpty()) {
			Map<String, Object> filtros = new HashMap<String, Object>();
			filtros.put("quantidadeDevedores", 30);
			filtros.put("anoSelecionado", anoSelecionado);
			if (devedores == null || devedores.isEmpty()) {
				devedores = financeiroService.findMaioresDevedores(filtros);
			}
		}
		aluno = alunoService.findById(devedores.get(posicao).getId());
		Util.addAtributoSessao("aluno", aluno);
		
		
		if (devedores.size() <= posicao) {
			return "";
		}
		return "verdevedor";
	}

	public Long getIdDevedor(int posicao) {
		if (devedores.size() <= posicao) {
			return 0L;
		}
		devedores.get(posicao).getId();
		if (devedores != null) {
			return devedores.get(posicao).getId();
		}
		return 0L;
	}

	public String getValorDevidoDevedor(int posicao) {
		Map<String, Object> filtros = new HashMap<String, Object>();
		filtros.put("quantidadeDevedores", 30);
		filtros.put("anoSelecionado", anoSelecionado);
		if (devedores == null || devedores.isEmpty()) {
			devedores = financeiroService.findMaioresDevedores(filtros);
		}
		if (devedores.size() <= posicao) {
			return "";
		}
		return Util.formatarDouble2Decimais(devedores.get(posicao).getTotalABerto());
	}

	public String editar(Long idprof) {
		setAluno(alunoService.findById(idprof));
		Util.addAtributoSessao("aluno", getAluno());
		return "cadastrar";
	}

	public String editarBol() {
		return editar(getBoleto().getPagador().getId());
	}
	
	public String editar() {
		return editar(getAluno().getId());
	}

	public boolean isAlunoSelecionado() {
		if (getAluno() == null) {
			return false;
		}
		return getAluno().getId() != null ? true : false;
	}

	public void onRowSelect(SelectEvent event) {
		Aluno al = (Aluno) event.getObject();
		FacesMessage msg = new FacesMessage("Car Selected");
		FacesContext.getCurrentInstance().addMessage(null, msg);
	}

	public LazyDataModel<Boleto> getLazyDataModelMes() {
		if (lazyListDataModelMes == null) {

			lazyListDataModelMes = new LazyDataModel<Boleto>() {

				@Override
				public Boleto getRowData(String rowKey) {
					return alunoService.findBoletoById(Long.valueOf(rowKey));
				}

				@Override
				public Object getRowKey(Boleto al) {
					return al.getId();
				}

				@Override
				public List<Boleto> load(int first, int pageSize, String order, SortOrder so,
						Map<String, Object> where) {

					Map<String, Object> filtros = new HashMap<String, Object>();

					filtros.putAll(where);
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

					Object obj = Util.getAtributoSessao("mesAtrasado");
					if (obj != null) {
						mesAtrasado = (int) obj;
					}
					filtros.put("mesAtrasado", mesAtrasado);
					filtros.put("anoSelecionado", anoSelecionado);

					List<Boleto> ol = financeiroService.findAlunoMes2(first, pageSize, orderByParam, orderParam, filtros);
					if (ol != null && ol.size() > 0) {
						lazyListDataModelMes.setRowCount(ol.size() +1);
						return ol;
					}

					this.setRowCount(Integer.parseInt(getTotalCriancasDevendo(mesAtrasado)));
					return null;
				}
			};
			lazyListDataModelMes.setRowCount(Integer.parseInt(getTotalCriancasDevendo(mesAtrasado)));
		}
		return lazyListDataModelMes;
	}
	
	public LazyDataModel<Aluno> getLazyDataModelContrato() {
		if (lazyListDataModelContrato == null) {

			lazyListDataModelContrato = new LazyDataModel<Aluno>() {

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
					if (filtros.containsKey("periodo")) {
						filtros.put("periodo", filtros.get("periodo").equals("MANHA") ? PerioddoEnum.MANHA
								: filtros.get("periodo").equals("TARDE") ? PerioddoEnum.TARDE : PerioddoEnum.INTEGRAL);
					}
					
					if (statusContrato != null ) {
						filtros.put("statusContrato", statusContrato);
					}

					filtros.put("anoSelecionado", anoSelecionado);

					if (filtros.containsKey("escola")) {
						String escolaSelecionada = filtros.get("escola").toString();
						
						for(EscolaEnum escola :EscolaEnum.values()) {
							if (escolaSelecionada.equals(escola.name())) {
								filtros.put("escola", escola);
							}
						}
					}

					String orderByParam = (order != null) ? order : "id";
					String orderParam = ("ASCENDING".equals(so.name())) ? "asc" : "desc";

					Object obj = Util.getAtributoSessao("mesAtrasado");
					if (obj != null) {
						mesAtrasado = (int) obj;
					}

					List<Aluno> ol = financeiroService.findAlunosStatusContrato(first, pageSize, orderByParam, orderParam, filtros);
					if (ol != null && ol.size() > 0) {
						lazyListDataModelContrato.setRowCount(Integer.parseInt(getTotalCriancasDevendo(mesAtrasado)));
						return ol;
					}

					this.setRowCount(Integer.parseInt(getTotalCriancasDevendo(mesAtrasado)));
					return null;
				}
			};
			lazyListDataModelContrato.setRowCount(Integer.parseInt(getTotalCriancasDevendo(mesAtrasado)));
		}
		return lazyListDataModelContrato;
	}

	public Aluno getAluno() {
		return aluno;
	}

	public void setAluno(Aluno aluno) {
		this.aluno = aluno;
	}

	public Boleto getBoleto() {
		return boleto;
	}

	public void setBoleto(Boleto boleto) {
		this.boleto = boleto;
		// pode chegar null quando a tabela atualiza sem nenhuma linha selecionada (ex.: botao
		// "Sincronizar com Sicoob", que faz update="tbl" mas nao seleciona boleto nenhum) -
		// sem esse check, dava NullPointerException e a atualizacao da tela inteira falhava.
		this.aluno = (boleto != null) ? boleto.getPagador() : null;
	}

	
	public Integer getAnoSelecionado() {
		return anoSelecionado;
	}

	public void setAnoSelecionado(Integer anoSelecionado) {
		this.anoSelecionado = anoSelecionado;
		Util.addAtributoSessao("anoSelecionado", anoSelecionado);
	}

	public void sincronizarBoletosComSicoobMes() {
		Map<String, Object> filtros = new HashMap<String, Object>();
		filtros.put("mesAtrasado", mesAtrasado);
		filtros.put("anoSelecionado", anoSelecionado);

		// sem paginacao (first=0, size=0) - sincroniza TODOS os boletos que batem com o filtro
		// do mes/ano selecionado nessa tela, nao so a pagina atual nem todos os boletos de cada
		// crianca (mesmo padrao ja usado em enviarMensagemBoletoAtrasado()).
		List<Boleto> boletos = financeiroService.findAlunoMes2(0, 0, "", "", filtros);
		int sucesso = 0;
		int erro = 0;
		for (Boleto boleto : boletos) {
			java.util.Date agora = new java.util.Date();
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
			new FacesMessage(FacesMessage.SEVERITY_INFO, "Sicoob",
				sucesso + " boleto(s) consultado(s) com sucesso, " + erro + " com erro"));
	}

	public void enviarMensagemBoletoAtrasado() {
		Map<String, Object> filtros = new HashMap<String, Object>();
		filtros.put("mesAtrasado", mesAtrasado);
		filtros.put("anoSelecionado", anoSelecionado);

		List<Aluno> ol = financeiroService.findAlunoMes(0, 0, "", "", filtros);
		for (Aluno aluno : ol) {
			if(!possuiMensagemEnviada(aluno.getId(), mesAtrasado, anoSelecionado)){
				if(!possuiPromessaAberta(aluno)){
					if(!aluno.getRemovido()){
						enviarMensagemBoletoAtrasado(aluno.getId());
					}
				}
			}
		}
	}
	
	
	public List<PromessaPagamentoBoleto> getPromessasContratoAberta(Aluno aluno) {
		List<PromessaPagamentoBoleto> promessas = new ArrayList<>();
		if (aluno.getId() != null) {
			promessas = promessaPagamentoService.findByAluno(aluno.getId(),true);
		}
		
		return promessas;
	}
	
	public boolean possuiPromessaAberta(Aluno aluno) {
		return !getPromessasContratoAberta(aluno).isEmpty();
	}
	
	public boolean possuiMensagemEnviada(long idAluno ){
		return possuiMensagemEnviada(idAluno, mesAtrasado, anoSelecionado);
	}
	
	public boolean possuiMensagemEnviada(long idAluno,int mes, int ano ){
		List<MensagemAluno> mensagens = mensagemAlunoService.findByParam(idAluno, String.valueOf(mes), String.valueOf(ano), CanalMensagem.WHATSAPP);
		return !mensagens.isEmpty();
	}

	public boolean possuiMensagemEnviada(long idAluno, TipoMensagem tipo){
		List<MensagemAluno> mensagens = mensagemAlunoService.findByParam(idAluno, String.valueOf(mesAtrasado), String.valueOf(anoSelecionado), CanalMensagem.WHATSAPP, tipo);
		return !mensagens.isEmpty();
	}

	public boolean possuiMensagemSuave1(long idAluno){
		return possuiMensagemEnviada(idAluno, TipoMensagem.AVISO_BOLETO_ATRASAO_MES);
	}

	public boolean possuiMensagemSuave2(long idAluno){
		return possuiMensagemEnviada(idAluno, TipoMensagem.AVISO_BOLETO_ATRASAO_MES_ALERTA_PRE_SUSPENSAO);
	}

	public boolean possuiMensagemSuave3(long idAluno){
		return possuiMensagemEnviada(idAluno, TipoMensagem.AVISO_BOLETO_ATRASAO_MES_ALERTA_SUSPENSAO);
	}

	public boolean possuiMensagemProtesto(long idAluno){
		return possuiMensagemEnviada(idAluno, TipoMensagem.AVISO_PROTESTO);
	}

	public boolean possuiMensagemFaltaPagamento(long idAluno){
		return possuiMensagemEnviada(idAluno, TipoMensagem.AVISO_TRANSPORTE_SERA_SUSPENSO_AMANHA);
	}

	public void saveStatusContrato(Aluno aluno) {
		alunoService.saveStatusCntrato(aluno, anoSelecionado);
	}
	
	
	private boolean contemTipo(List<MensagemAluno> mensagens, TipoMensagem tipo) {
		for(MensagemAluno mensagem : mensagens) {
			if(mensagem.getTipo().equals(tipo)) {
				return true;
			}
		}
		return false;
	}
	
	public void enviarMensagemBoletoAtrasado(long idAluno) {
		Aluno aluno = alunoService.findById(idAluno);

		Calendar c = Calendar.getInstance();
		c.set(Calendar.MONTH, mesAtrasado -1 );
		c.set(Calendar.YEAR,anoSelecionado);
		
		Calendar hj = Calendar.getInstance();
		
		
		String  mensagem = "atrasado";
		if(c.get(Calendar.YEAR) < hj.get(Calendar.YEAR)) {
			mensagem = "aviso_vencimento_boleto2";
		}
		
		if(c.get(Calendar.YEAR) <= hj.get(Calendar.YEAR)) {
			if(c.get(Calendar.MONTH) < hj.get(Calendar.MONTH)) {
				mensagem = "aviso_vencimento_boleto2";
			}
		}
		
		if(c.get(Calendar.YEAR) <= hj.get(Calendar.YEAR)) {
			if(c.get(Calendar.MONTH) <= hj.get(Calendar.MONTH)) {
				if( hj.get(Calendar.DAY_OF_MONTH) > 20) {
					mensagem = "aviso_vencimento_boleto2";
				}
			}
		}
		
		List<Parametro> parametros = new ArrayList<Parametro>();
		List<MensagemAluno> mensagens= mensagemAlunoService.findByParam(idAluno, mesAtrasado+"", anoSelecionado+"", CanalMensagem.WHATSAPP);
		
		if(mensagens == null || mensagens.isEmpty()) {
			mensagem = "suave";
			parametros.add(new Parametro("dia", getMes(mesAtrasado)));
			
			
		}else if(contemTipo(mensagens,TipoMensagem.AVISO_BOLETO_ATRASAO_MES_ALERTA_PRE_SUSPENSAO)) {
			mensagem = "suave3";
			parametros.add(new Parametro("1", getNomeResponsavelDevedor(aluno, anoSelecionado)));
		}else {
			mensagem = "suave2";
			parametros.add(new Parametro("1", getNomeResponsavelDevedor(aluno, anoSelecionado)));
			parametros.add(new Parametro("2", getMes(mesAtrasado))); // esta ok
			parametros.add(new Parametro("3", " 20 de " + getMes(mesAtrasado))); //+10 dias do vencimento
		}

		List<String> telefones = aluno.contatosWhatsValido();
		
		if(telefones == null || telefones.isEmpty()) {
			telefones = new ArrayList<String>();
			if(aluno.getContatoTelefone1() != null && aluno.getContatoTelefone1().length() > 7) {
				telefones.add(aluno.getContatoTelefone1());
			}
			if(aluno.getContatoTelefone2() != null && aluno.getContatoTelefone2().length() > 7) {
				telefones.add(aluno.getContatoTelefone2());
			}
			if(aluno.getContatoTelefone3() != null && aluno.getContatoTelefone3().length() > 7) {
				telefones.add(aluno.getContatoTelefone3());
			}
			if(aluno.getContatoTelefone4() != null && aluno.getContatoTelefone4().length() > 7) {
				telefones.add(aluno.getContatoTelefone4());
			}
			if(aluno.getContatoTelefone5() != null && aluno.getContatoTelefone5().length() > 7) {
				telefones.add(aluno.getContatoTelefone5());
			}
		}
		enviarWhats(aluno, mensagem, parametros, telefones);

	}

	private void enviarWhats(Aluno aluno, String mensagem, List<Parametro> parametros, List<String> telefones) {
		if(telefones != null && !telefones.isEmpty()) {
			if (aluno.isJaTestousContatosWhats() != null && aluno.isJaTestousContatosWhats()) {
				for (String telefone : telefones) {
					
					boolean enviado = EnviadorWhats.enviarWhats(mensagem, telefone, parametros);

					
					
					if (enviado) {
						MensagemAluno msg = new MensagemAluno();
						msg.setAluno(aluno);
						msg.setMes(mesAtrasado);
						msg.setAno(anoSelecionado);
						msg.setMensagem(
								"Aviso de Vencimento boleto Olá nome da pessoa, verificamos em nosso sistema que o seu boleto com vencimento em MESVENCIMENTO encontra-se aberto. Lembramos que conforme contrato o transporte fica sujeito a suspensão e posterior cancelamento caso a situação não seja regularizada em até 10 dias. caso tenha efetuado o pagamento favor desconsiderar. Tefamel - Transporte Escolar Favo de Mel");
						
						if(mensagem.equalsIgnoreCase("suave")) {
							msg.setTipo(TipoMensagem.AVISO_BOLETO_ATRASAO_MES);
						}else if(mensagem.equalsIgnoreCase("suave2")) {
							msg.setTipo(TipoMensagem.AVISO_BOLETO_ATRASAO_MES_ALERTA_PRE_SUSPENSAO);
						}else {
							msg.setTipo(TipoMensagem.AVISO_BOLETO_ATRASAO_MES_ALERTA_SUSPENSAO);
						}
						
						msg.setCanalMensagem(CanalMensagem.WHATSAPP);
						msg.setNumeroWhats(telefone);
						mensagemAlunoService.save(msg);
						
						FacesContext.getCurrentInstance().addMessage(null, new FacesMessage(FacesMessage.SEVERITY_INFO, "Info",
								"Mensagem enviada com sucesso para  " + telefone));
					}

				}
			} else {

				if (telefones.get(0) != null) {
					boolean enviado = EnviadorWhats.enviarWhats(mensagem, telefones.get(0), parametros);
					aluno.setContato1WhatsValido(enviado);

					if (enviado) {
						MensagemAluno msg = new MensagemAluno();
						msg.setAluno(aluno);
						msg.setMes(mesAtrasado);
						msg.setAno(anoSelecionado);
						msg.setMensagem(
								"Aviso de Vencimento boleto Olá nome da pessoa, verificamos em nosso sistema que o seu boleto com vencimento em MESVENCIMENTO encontra-se aberto. Lembramos que conforme contrato o transporte fica sujeito a suspensão e posterior cancelamento caso a situação não seja regularizada em até 10 dias. caso tenha efetuado o pagamento favor desconsiderar. Tefamel - Transporte Escolar Favo de Mel");
						if(mensagem.equalsIgnoreCase("suave")) {
							msg.setTipo(TipoMensagem.AVISO_BOLETO_ATRASAO_MES);
						}else if(mensagem.equalsIgnoreCase("suave2")) {
							msg.setTipo(TipoMensagem.AVISO_BOLETO_ATRASAO_MES_ALERTA_PRE_SUSPENSAO);
						}else {
							msg.setTipo(TipoMensagem.AVISO_BOLETO_ATRASAO_MES_ALERTA_SUSPENSAO);
						}
						msg.setCanalMensagem(CanalMensagem.WHATSAPP);
						msg.setNumeroWhats(telefones.get(0));
						mensagemAlunoService.save(msg);
						
						FacesContext.getCurrentInstance().addMessage(null, new FacesMessage(FacesMessage.SEVERITY_INFO, "Info",
								"Mensagem enviada com sucesso para  " + telefones.get(0)));
					}
				}

				if (telefones.size() > 1 && telefones.get(1) != null) {
					boolean enviado = EnviadorWhats.enviarWhats(mensagem, telefones.get(1), parametros);
					aluno.setContato2WhatsValido(enviado);

					if (enviado) {
						MensagemAluno msg = new MensagemAluno();
						msg.setAluno(aluno);
						msg.setMes(mesAtrasado);
						msg.setAno(anoSelecionado);
						msg.setMensagem(
								"Aviso de Vencimento boleto Olá nome da pessoa, verificamos em nosso sistema que o seu boleto com vencimento em MESVENCIMENTO encontra-se aberto. Lembramos que conforme contrato o transporte fica sujeito a suspensão e posterior cancelamento caso a situação não seja regularizada em até 10 dias. caso tenha efetuado o pagamento favor desconsiderar. Tefamel - Transporte Escolar Favo de Mel");
						if(mensagem.equalsIgnoreCase("suave")) {
							msg.setTipo(TipoMensagem.AVISO_BOLETO_ATRASAO_MES);
						}else if(mensagem.equalsIgnoreCase("suave2")) {
							msg.setTipo(TipoMensagem.AVISO_BOLETO_ATRASAO_MES_ALERTA_PRE_SUSPENSAO);
						}else {
							msg.setTipo(TipoMensagem.AVISO_BOLETO_ATRASAO_MES_ALERTA_SUSPENSAO);
						}
						msg.setCanalMensagem(CanalMensagem.WHATSAPP);
						msg.setNumeroWhats(telefones.get(1));
						mensagemAlunoService.save(msg);
						
						FacesContext.getCurrentInstance().addMessage(null, new FacesMessage(FacesMessage.SEVERITY_INFO, "Info",
								"Mensagem enviada com sucesso para  " + telefones.get(1)));

					}
				}

				if (telefones.size() > 2 && telefones.get(2) != null) {
					boolean enviado = EnviadorWhats.enviarWhats(mensagem, telefones.get(2), parametros);
					aluno.setContato3WhatsValido(enviado);
					if (enviado) {
						MensagemAluno msg = new MensagemAluno();
						msg.setAluno(aluno);
						msg.setMes(mesAtrasado);
						msg.setAno(anoSelecionado);
						msg.setMensagem(
								"Aviso de Vencimento boleto Olá nome da pessoa, verificamos em nosso sistema que o seu boleto com vencimento em MESVENCIMENTO encontra-se aberto. Lembramos que conforme contrato o transporte fica sujeito a suspensão e posterior cancelamento caso a situação não seja regularizada em até 10 dias. caso tenha efetuado o pagamento favor desconsiderar. Tefamel - Transporte Escolar Favo de Mel");
						
						if(mensagem.equalsIgnoreCase("suave")) {
							msg.setTipo(TipoMensagem.AVISO_BOLETO_ATRASAO_MES);
						}else if(mensagem.equalsIgnoreCase("suave2")) {
							msg.setTipo(TipoMensagem.AVISO_BOLETO_ATRASAO_MES_ALERTA_PRE_SUSPENSAO);
						}else {
							msg.setTipo(TipoMensagem.AVISO_BOLETO_ATRASAO_MES_ALERTA_SUSPENSAO);
						}
						
						msg.setCanalMensagem(CanalMensagem.WHATSAPP);
						msg.setNumeroWhats(telefones.get(2));
						mensagemAlunoService.save(msg);
						FacesContext.getCurrentInstance().addMessage(null, new FacesMessage(FacesMessage.SEVERITY_INFO, "Info",
								"Mensagem enviada com sucesso para  " + telefones.get(2)));
					}

				}

				if (telefones.size() > 3 && telefones.get(3) != null) {
					boolean enviado = EnviadorWhats.enviarWhats(mensagem, telefones.get(3), parametros);
					aluno.setContato4WhatsValido(enviado);

					if (enviado) {
						MensagemAluno msg = new MensagemAluno();
						msg.setAluno(aluno);
						msg.setMes(mesAtrasado);
						msg.setAno(anoSelecionado);
						msg.setMensagem(
								"Aviso de Vencimento boleto Olá nome da pessoa, verificamos em nosso sistema que o seu boleto com vencimento em MESVENCIMENTO encontra-se aberto. Lembramos que conforme contrato o transporte fica sujeito a suspensão e posterior cancelamento caso a situação não seja regularizada em até 10 dias. caso tenha efetuado o pagamento favor desconsiderar. Tefamel - Transporte Escolar Favo de Mel");
						
						if(mensagem.equalsIgnoreCase("suave")) {
							msg.setTipo(TipoMensagem.AVISO_BOLETO_ATRASAO_MES);
						}else if(mensagem.equalsIgnoreCase("suave2")) {
							msg.setTipo(TipoMensagem.AVISO_BOLETO_ATRASAO_MES_ALERTA_PRE_SUSPENSAO);
						}else {
							msg.setTipo(TipoMensagem.AVISO_BOLETO_ATRASAO_MES_ALERTA_SUSPENSAO);
						}
						
						msg.setCanalMensagem(CanalMensagem.WHATSAPP);
						msg.setNumeroWhats(telefones.get(3));
						mensagemAlunoService.save(msg);
						
						FacesContext.getCurrentInstance().addMessage(null, new FacesMessage(FacesMessage.SEVERITY_INFO, "Info",
								"Mensagem enviada com sucesso para  " + telefones.get(3)));
					}
				}

				if (telefones.size() > 4 && telefones.get(4) != null) {
					boolean enviado = EnviadorWhats.enviarWhats(mensagem, telefones.get(4), parametros);
					aluno.setContato5WhatsValido(enviado);

					if (enviado) {
						MensagemAluno msg = new MensagemAluno();
						msg.setAluno(aluno);
						msg.setMes(mesAtrasado);
						msg.setAno(anoSelecionado);
						msg.setMensagem(
								"Aviso de Vencimento boleto Olá nome da pessoa, verificamos em nosso sistema que o seu boleto com vencimento em MESVENCIMENTO encontra-se aberto. Lembramos que conforme contrato o transporte fica sujeito a suspensão e posterior cancelamento caso a situação não seja regularizada em até 10 dias. caso tenha efetuado o pagamento favor desconsiderar. Tefamel - Transporte Escolar Favo de Mel");
						
						if(mensagem.equalsIgnoreCase("suave")) {
							msg.setTipo(TipoMensagem.AVISO_BOLETO_ATRASAO_MES);
						}else if(mensagem.equalsIgnoreCase("suave2")) {
							msg.setTipo(TipoMensagem.AVISO_BOLETO_ATRASAO_MES_ALERTA_PRE_SUSPENSAO);
						}else {
							msg.setTipo(TipoMensagem.AVISO_BOLETO_ATRASAO_MES_ALERTA_SUSPENSAO);
						}
						
						msg.setCanalMensagem(CanalMensagem.WHATSAPP);
						msg.setNumeroWhats(telefones.get(4));
						mensagemAlunoService.save(msg);
						
						FacesContext.getCurrentInstance().addMessage(null, new FacesMessage(FacesMessage.SEVERITY_INFO, "Info",
								"Mensagem enviada com sucesso para  " + telefones.get(4)));
					}

				}

				aluno.setJaTestousContatosWhats(true);
				alunoService.saveContado(aluno);
				
			
			}
		}
	}
	
	public void enviarMensagemSuspensaoContrato(long idAluno) {
		Aluno aluno = alunoService.findById(idAluno);
		List<Parametro> parametros = new ArrayList<Parametro>();
		parametros.add(new Parametro("1", getNomeResponsavelDevedor(aluno, anoSelecionado)));
		parametros.add(new Parametro("2", getMes(mesAtrasado)));

		List<String> telefones = aluno.contatosWhatsValido();

		if (aluno.isJaTestousContatosWhats() != null && aluno.isJaTestousContatosWhats()) {
			for (String telefone : telefones) {
				boolean enviado = EnviadorWhats.enviarWhats("suspensao_contrato", telefone, parametros);

				if (enviado) {
					MensagemAluno msg = new MensagemAluno();
					msg.setAluno(aluno);
					msg.setMes(mesAtrasado);
					msg.setAno(anoSelecionado);
					msg.setMensagem(
							"Olá {{1}}, devido ao NÃO pagamento do boleto de  {{2}} e conforme contrato que prevê a suspensão do transporte 10 dias após o vencimento, a Tefamel transporte escolar está suspendendo o transporte até que seja regularizado os pagamentos."
+"Lembramos que após a suspensão do contrato, fica possível o CANCELAMENTO do contrato e a vaga da criança fica disponível para outra."
+"Para evitar o cancelamento e a perda da vaga, entre em contato imediatamente para regularizar sua situação."
+"Tefamel - Transporte Escolar Favo de Mel");
					msg.setTipo(TipoMensagem.AVISO_TRANSPORTE_SERA_SUSPENSO_AMANHA);
					msg.setCanalMensagem(CanalMensagem.WHATSAPP);
					msg.setNumeroWhats(telefone);
					mensagemAlunoService.save(msg);
				}

			}
		} else {

			if (telefones.get(0) != null) {
				boolean enviado = EnviadorWhats.enviarWhats("aviso_vencimento_boleto2", telefones.get(0), parametros);
				aluno.setContato1WhatsValido(enviado);

				if (enviado) {
					MensagemAluno msg = new MensagemAluno();
					msg.setAluno(aluno);
					msg.setMes(mesAtrasado);
					msg.setAno(anoSelecionado);
					msg.setMensagem(
							"Olá {{1}}, devido ao NÃO pagamento do boleto de  {{2}} e conforme contrato que prevê a suspensão do transporte 10 dias após o vencimento, a Tefamel transporte escolar está suspendendo o transporte até que seja regularizado os pagamentos."
+"Lembramos que após a suspensão do contrato, fica possível o CANCELAMENTO do contrato e a vaga da criança fica disponível para outra."
+"Para evitar o cancelamento e a perda da vaga, entre em contato imediatamente para regularizar sua situação."
+"Tefamel - Transporte Escolar Favo de Mel");
					msg.setTipo(TipoMensagem.AVISO_TRANSPORTE_SERA_SUSPENSO_AMANHA);
					msg.setCanalMensagem(CanalMensagem.WHATSAPP);
					msg.setNumeroWhats(telefones.get(0));
					mensagemAlunoService.save(msg);
				}
			}

			if (telefones.size() > 1 && telefones.get(1) != null) {
				boolean enviado = EnviadorWhats.enviarWhats("aviso_vencimento_boleto2", telefones.get(1), parametros);
				aluno.setContato2WhatsValido(enviado);

				if (enviado) {
					MensagemAluno msg = new MensagemAluno();
					msg.setAluno(aluno);
					msg.setMes(mesAtrasado);
					msg.setAno(anoSelecionado);
					msg.setMensagem(
							"Olá {{1}}, devido ao NÃO pagamento do boleto de  {{2}} e conforme contrato que prevê a suspensão do transporte 10 dias após o vencimento, a Tefamel transporte escolar está suspendendo o transporte até que seja regularizado os pagamentos."
+"Lembramos que após a suspensão do contrato, fica possível o CANCELAMENTO do contrato e a vaga da criança fica disponível para outra."
+"Para evitar o cancelamento e a perda da vaga, entre em contato imediatamente para regularizar sua situação."
+"Tefamel - Transporte Escolar Favo de Mel");
					msg.setTipo(TipoMensagem.AVISO_TRANSPORTE_SERA_SUSPENSO_AMANHA);
					msg.setCanalMensagem(CanalMensagem.WHATSAPP);
					msg.setNumeroWhats(telefones.get(1));
					mensagemAlunoService.save(msg);

				}
			}

			if (telefones.size() > 2 && telefones.get(2) != null) {
				boolean enviado = EnviadorWhats.enviarWhats("aviso_vencimento_boleto2", telefones.get(2), parametros);
				aluno.setContato3WhatsValido(enviado);
				if (enviado) {
					MensagemAluno msg = new MensagemAluno();
					msg.setAluno(aluno);
					msg.setMes(mesAtrasado);
					msg.setAno(anoSelecionado);
					msg.setMensagem(
							"Olá {{1}}, devido ao NÃO pagamento do boleto de  {{2}} e conforme contrato que prevê a suspensão do transporte 10 dias após o vencimento, a Tefamel transporte escolar está suspendendo o transporte até que seja regularizado os pagamentos."
+"Lembramos que após a suspensão do contrato, fica possível o CANCELAMENTO do contrato e a vaga da criança fica disponível para outra."
+"Para evitar o cancelamento e a perda da vaga, entre em contato imediatamente para regularizar sua situação."
+"Tefamel - Transporte Escolar Favo de Mel");
					msg.setTipo(TipoMensagem.AVISO_TRANSPORTE_SERA_SUSPENSO_AMANHA);
					msg.setCanalMensagem(CanalMensagem.WHATSAPP);
					msg.setNumeroWhats(telefones.get(2));
					mensagemAlunoService.save(msg);
				}

			}

			if (telefones.size() > 3 && telefones.get(3) != null) {
				boolean enviado = EnviadorWhats.enviarWhats("aviso_vencimento_boleto2", telefones.get(3), parametros);
				aluno.setContato4WhatsValido(enviado);

				if (enviado) {
					MensagemAluno msg = new MensagemAluno();
					msg.setAluno(aluno);
					msg.setMes(mesAtrasado);
					msg.setAno(anoSelecionado);
					msg.setMensagem(
							"Olá {{1}}, devido ao NÃO pagamento do boleto de  {{2}} e conforme contrato que prevê a suspensão do transporte 10 dias após o vencimento, a Tefamel transporte escolar está suspendendo o transporte até que seja regularizado os pagamentos."
+"Lembramos que após a suspensão do contrato, fica possível o CANCELAMENTO do contrato e a vaga da criança fica disponível para outra."
+"Para evitar o cancelamento e a perda da vaga, entre em contato imediatamente para regularizar sua situação."
+"Tefamel - Transporte Escolar Favo de Mel");
					msg.setTipo(TipoMensagem.AVISO_TRANSPORTE_SERA_SUSPENSO_AMANHA);
					msg.setCanalMensagem(CanalMensagem.WHATSAPP);
					msg.setNumeroWhats(telefones.get(3));
					mensagemAlunoService.save(msg);
				}
			}

			if (telefones.size() > 4 && telefones.get(4) != null) {
				boolean enviado = EnviadorWhats.enviarWhats("aviso_vencimento_boleto2", telefones.get(4), parametros);
				aluno.setContato5WhatsValido(enviado);

				if (enviado) {
					MensagemAluno msg = new MensagemAluno();
					msg.setAluno(aluno);
					msg.setMes(mesAtrasado);
					msg.setAno(anoSelecionado);
					msg.setMensagem(
							"Olá {{1}}, devido ao NÃO pagamento do boleto de  {{2}} e conforme contrato que prevê a suspensão do transporte 10 dias após o vencimento, a Tefamel transporte escolar está suspendendo o transporte até que seja regularizado os pagamentos."
+"Lembramos que após a suspensão do contrato, fica possível o CANCELAMENTO do contrato e a vaga da criança fica disponível para outra."
+"Para evitar o cancelamento e a perda da vaga, entre em contato imediatamente para regularizar sua situação."
+"Tefamel - Transporte Escolar Favo de Mel");
					msg.setTipo(TipoMensagem.AVISO_TRANSPORTE_SERA_SUSPENSO_AMANHA);
					msg.setCanalMensagem(CanalMensagem.WHATSAPP);
					msg.setNumeroWhats(telefones.get(4));
					mensagemAlunoService.save(msg);
				}

			}

			aluno.setJaTestousContatosWhats(true);
			alunoService.saveContado(aluno);
		}
	}
	
	// Template "protesto2" aprovado no Wati.io - {{1}} e a data (hoje + 7 dias)
	// em que o boleto sera encaminhado para protesto.
	private String getDataProtesto() {
		Calendar c = Calendar.getInstance();
		c.add(Calendar.DAY_OF_MONTH, 7);
		return new SimpleDateFormat("dd/MM/yyyy").format(c.getTime());
	}

	public void enviarMensagemAvisoProtesto(long idAluno) {
		Aluno aluno = alunoService.findById(idAluno);
		List<Parametro> parametros = new ArrayList<Parametro>();
		parametros.add(new Parametro("1", getDataProtesto()));

		List<String> telefones = aluno.contatosWhatsValido();

		// mesmo fallback do enviarMensagemBoletoAtrasado: se ainda nao tem nenhum
		// contato marcado como "testado"/valido, usa os telefones brutos do
		// cadastro - sem isso, telefones ficava vazio e o telefones.get(0) la
		// embaixo estourava IndexOutOfBoundsException (falha silenciosa no ajax,
		// sem nenhuma mensagem de erro pro usuario).
		if (telefones == null || telefones.isEmpty()) {
			telefones = new ArrayList<String>();
			if (aluno.getContatoTelefone1() != null && aluno.getContatoTelefone1().length() > 7) {
				telefones.add(aluno.getContatoTelefone1());
			}
			if (aluno.getContatoTelefone2() != null && aluno.getContatoTelefone2().length() > 7) {
				telefones.add(aluno.getContatoTelefone2());
			}
			if (aluno.getContatoTelefone3() != null && aluno.getContatoTelefone3().length() > 7) {
				telefones.add(aluno.getContatoTelefone3());
			}
			if (aluno.getContatoTelefone4() != null && aluno.getContatoTelefone4().length() > 7) {
				telefones.add(aluno.getContatoTelefone4());
			}
			if (aluno.getContatoTelefone5() != null && aluno.getContatoTelefone5().length() > 7) {
				telefones.add(aluno.getContatoTelefone5());
			}
		}

		if (telefones.isEmpty()) {
			FacesContext.getCurrentInstance().addMessage(null, new FacesMessage(FacesMessage.SEVERITY_WARN, "Aviso",
					"Nenhum telefone cadastrado para " + aluno.getNomeAluno()));
			return;
		}

		if (aluno.isJaTestousContatosWhats() != null && aluno.isJaTestousContatosWhats()) {
			for (String telefone : telefones) {
				boolean enviado = EnviadorWhats.enviarWhats("protesto2", telefone, parametros);

				if (enviado) {
					MensagemAluno msg = new MensagemAluno();
					msg.setAluno(aluno);
					msg.setMes(mesAtrasado);
					msg.setAno(anoSelecionado);
					msg.setMensagem(
							"Olá, precisamos com urgência falar sobre o boleto que está em aberto, pois o sistema automaticamente enviará para protesto. Ele será encaminhado para protesto no dia {{1}}, por favor retorne o quanto antes e evite ser protestado. Att.");
					msg.setTipo(TipoMensagem.AVISO_PROTESTO);
					msg.setCanalMensagem(CanalMensagem.WHATSAPP);
					msg.setNumeroWhats(telefone);
					mensagemAlunoService.save(msg);

					FacesContext.getCurrentInstance().addMessage(null, new FacesMessage(FacesMessage.SEVERITY_INFO, "Info",
							"Aviso de protesto enviado com sucesso para  " + telefone));
				}
			}
		} else {

			if (telefones.get(0) != null) {
				boolean enviado = EnviadorWhats.enviarWhats("protesto2", telefones.get(0), parametros);
				aluno.setContato1WhatsValido(enviado);

				if (enviado) {
					MensagemAluno msg = new MensagemAluno();
					msg.setAluno(aluno);
					msg.setMes(mesAtrasado);
					msg.setAno(anoSelecionado);
					msg.setMensagem(
							"Olá, precisamos com urgência falar sobre o boleto que está em aberto, pois o sistema automaticamente enviará para protesto. Ele será encaminhado para protesto no dia {{1}}, por favor retorne o quanto antes e evite ser protestado. Att.");
					msg.setTipo(TipoMensagem.AVISO_PROTESTO);
					msg.setCanalMensagem(CanalMensagem.WHATSAPP);
					msg.setNumeroWhats(telefones.get(0));
					mensagemAlunoService.save(msg);

					FacesContext.getCurrentInstance().addMessage(null, new FacesMessage(FacesMessage.SEVERITY_INFO, "Info",
							"Aviso de protesto enviado com sucesso para  " + telefones.get(0)));
				}
			}

			if (telefones.size() > 1 && telefones.get(1) != null) {
				boolean enviado = EnviadorWhats.enviarWhats("protesto2", telefones.get(1), parametros);
				aluno.setContato2WhatsValido(enviado);

				if (enviado) {
					MensagemAluno msg = new MensagemAluno();
					msg.setAluno(aluno);
					msg.setMes(mesAtrasado);
					msg.setAno(anoSelecionado);
					msg.setMensagem(
							"Olá, precisamos com urgência falar sobre o boleto que está em aberto, pois o sistema automaticamente enviará para protesto. Ele será encaminhado para protesto no dia {{1}}, por favor retorne o quanto antes e evite ser protestado. Att.");
					msg.setTipo(TipoMensagem.AVISO_PROTESTO);
					msg.setCanalMensagem(CanalMensagem.WHATSAPP);
					msg.setNumeroWhats(telefones.get(1));
					mensagemAlunoService.save(msg);

					FacesContext.getCurrentInstance().addMessage(null, new FacesMessage(FacesMessage.SEVERITY_INFO, "Info",
							"Aviso de protesto enviado com sucesso para  " + telefones.get(1)));
				}
			}

			if (telefones.size() > 2 && telefones.get(2) != null) {
				boolean enviado = EnviadorWhats.enviarWhats("protesto2", telefones.get(2), parametros);
				aluno.setContato3WhatsValido(enviado);

				if (enviado) {
					MensagemAluno msg = new MensagemAluno();
					msg.setAluno(aluno);
					msg.setMes(mesAtrasado);
					msg.setAno(anoSelecionado);
					msg.setMensagem(
							"Olá, precisamos com urgência falar sobre o boleto que está em aberto, pois o sistema automaticamente enviará para protesto. Ele será encaminhado para protesto no dia {{1}}, por favor retorne o quanto antes e evite ser protestado. Att.");
					msg.setTipo(TipoMensagem.AVISO_PROTESTO);
					msg.setCanalMensagem(CanalMensagem.WHATSAPP);
					msg.setNumeroWhats(telefones.get(2));
					mensagemAlunoService.save(msg);

					FacesContext.getCurrentInstance().addMessage(null, new FacesMessage(FacesMessage.SEVERITY_INFO, "Info",
							"Aviso de protesto enviado com sucesso para  " + telefones.get(2)));
				}
			}

			if (telefones.size() > 3 && telefones.get(3) != null) {
				boolean enviado = EnviadorWhats.enviarWhats("protesto2", telefones.get(3), parametros);
				aluno.setContato4WhatsValido(enviado);

				if (enviado) {
					MensagemAluno msg = new MensagemAluno();
					msg.setAluno(aluno);
					msg.setMes(mesAtrasado);
					msg.setAno(anoSelecionado);
					msg.setMensagem(
							"Olá, precisamos com urgência falar sobre o boleto que está em aberto, pois o sistema automaticamente enviará para protesto. Ele será encaminhado para protesto no dia {{1}}, por favor retorne o quanto antes e evite ser protestado. Att.");
					msg.setTipo(TipoMensagem.AVISO_PROTESTO);
					msg.setCanalMensagem(CanalMensagem.WHATSAPP);
					msg.setNumeroWhats(telefones.get(3));
					mensagemAlunoService.save(msg);

					FacesContext.getCurrentInstance().addMessage(null, new FacesMessage(FacesMessage.SEVERITY_INFO, "Info",
							"Aviso de protesto enviado com sucesso para  " + telefones.get(3)));
				}
			}

			if (telefones.size() > 4 && telefones.get(4) != null) {
				boolean enviado = EnviadorWhats.enviarWhats("protesto2", telefones.get(4), parametros);
				aluno.setContato5WhatsValido(enviado);

				if (enviado) {
					MensagemAluno msg = new MensagemAluno();
					msg.setAluno(aluno);
					msg.setMes(mesAtrasado);
					msg.setAno(anoSelecionado);
					msg.setMensagem(
							"Olá, precisamos com urgência falar sobre o boleto que está em aberto, pois o sistema automaticamente enviará para protesto. Ele será encaminhado para protesto no dia {{1}}, por favor retorne o quanto antes e evite ser protestado. Att.");
					msg.setTipo(TipoMensagem.AVISO_PROTESTO);
					msg.setCanalMensagem(CanalMensagem.WHATSAPP);
					msg.setNumeroWhats(telefones.get(4));
					mensagemAlunoService.save(msg);

					FacesContext.getCurrentInstance().addMessage(null, new FacesMessage(FacesMessage.SEVERITY_INFO, "Info",
							"Aviso de protesto enviado com sucesso para  " + telefones.get(4)));
				}
			}

			aluno.setJaTestousContatosWhats(true);
			alunoService.saveContado(aluno);
		}
	}

	public void enviarMensagemCobrancaProtesto(long idAluno) {
		Aluno aluno = alunoService.findById(idAluno);
		List<Parametro> parametros = new ArrayList<Parametro>();
		String mensagemCobrancaProtesto = "Olá, devido a falta falta de acordo estamos enviando a sua divida "
				+ "para protesto em cartório e também cadastro junto ao sistema de proteção de crédito. "
				+ "att. Favo de Mel transporte Escolar,";

		List<String> telefones = aluno.contatosWhatsValido();

		// mesmo fallback do enviarMensagemAvisoProtesto.
		if (telefones == null || telefones.isEmpty()) {
			telefones = new ArrayList<String>();
			if (aluno.getContatoTelefone1() != null && aluno.getContatoTelefone1().length() > 7) {
				telefones.add(aluno.getContatoTelefone1());
			}
			if (aluno.getContatoTelefone2() != null && aluno.getContatoTelefone2().length() > 7) {
				telefones.add(aluno.getContatoTelefone2());
			}
			if (aluno.getContatoTelefone3() != null && aluno.getContatoTelefone3().length() > 7) {
				telefones.add(aluno.getContatoTelefone3());
			}
			if (aluno.getContatoTelefone4() != null && aluno.getContatoTelefone4().length() > 7) {
				telefones.add(aluno.getContatoTelefone4());
			}
			if (aluno.getContatoTelefone5() != null && aluno.getContatoTelefone5().length() > 7) {
				telefones.add(aluno.getContatoTelefone5());
			}
		}

		if (telefones.isEmpty()) {
			FacesContext.getCurrentInstance().addMessage(null, new FacesMessage(FacesMessage.SEVERITY_WARN, "Aviso",
					"Nenhum telefone cadastrado para " + aluno.getNomeAluno()));
			return;
		}

		for (String telefone : telefones) {
			boolean enviado = EnviadorWhats.enviarWhats("envio_cobranca_protesto", telefone, parametros);

			if (enviado) {
				MensagemAluno msg = new MensagemAluno();
				msg.setAluno(aluno);
				msg.setMes(mesAtrasado);
				msg.setAno(anoSelecionado);
				msg.setMensagem(mensagemCobrancaProtesto);
				msg.setTipo(TipoMensagem.ENVIO_PROTESTO_CARTORIO);
				msg.setCanalMensagem(CanalMensagem.WHATSAPP);
				msg.setNumeroWhats(telefone);
				mensagemAlunoService.save(msg);

				FacesContext.getCurrentInstance().addMessage(null, new FacesMessage(FacesMessage.SEVERITY_INFO, "Info",
						"Aviso de envio para cartório/SPC enviado com sucesso para  " + telefone));
			}
		}
	}

	/**
	 * Botao "Enviar pra Cartorio" da tela de devedores - diferente do botao de
	 * mensagem (enviarMensagemCobrancaProtesto), esse nao manda WhatsApp: so
	 * marca o contrato como protestado/enviado pra cobranca CDL (mesmos campos
	 * que a tela protestos.xhtml usa pra listar quem esta nessa fila), usando o
	 * mesmo metodo que o fluxo manual de protesto ja usa (DevedorService.
	 * enviarParaProtesto()).
	 */
	public void enviarContratoParaCartorio(ContratoAluno contrato) {
		if (contrato == null) {
			FacesContext.getCurrentInstance().addMessage(null, new FacesMessage(FacesMessage.SEVERITY_WARN, "Aviso",
					"Boleto sem contrato associado."));
			return;
		}
		devedorService.enviarParaProtesto(contrato);
		FacesContext.getCurrentInstance().addMessage(null, new FacesMessage(FacesMessage.SEVERITY_INFO, "Info",
				"Contrato nº " + contrato.getNumero() + " marcado como protestado e enviado pra fila do cartório."));
	}

	public void enviarMensagemFaltaPagamento(long idAluno) {
		Aluno aluno = alunoService.findById(idAluno);
		List<Parametro> parametros = new ArrayList<Parametro>();

		List<String> telefones = aluno.contatosWhatsValido();

		if (telefones == null || telefones.isEmpty()) {
			telefones = new ArrayList<String>();
			if (aluno.getContatoTelefone1() != null && aluno.getContatoTelefone1().length() > 7) {
				telefones.add(aluno.getContatoTelefone1());
			}
			if (aluno.getContatoTelefone2() != null && aluno.getContatoTelefone2().length() > 7) {
				telefones.add(aluno.getContatoTelefone2());
			}
			if (aluno.getContatoTelefone3() != null && aluno.getContatoTelefone3().length() > 7) {
				telefones.add(aluno.getContatoTelefone3());
			}
			if (aluno.getContatoTelefone4() != null && aluno.getContatoTelefone4().length() > 7) {
				telefones.add(aluno.getContatoTelefone4());
			}
			if (aluno.getContatoTelefone5() != null && aluno.getContatoTelefone5().length() > 7) {
				telefones.add(aluno.getContatoTelefone5());
			}
		}

		if (telefones.isEmpty()) {
			FacesContext.getCurrentInstance().addMessage(null, new FacesMessage(FacesMessage.SEVERITY_WARN, "Aviso",
					"Nenhum telefone cadastrado para " + aluno.getNomeAluno()));
			return;
		}

		if (aluno.isJaTestousContatosWhats() != null && aluno.isJaTestousContatosWhats()) {
			for (String telefone : telefones) {
				boolean enviado = EnviadorWhats.enviarWhats("faltapagmento", telefone, parametros);

				if (enviado) {
					MensagemAluno msg = new MensagemAluno();
					msg.setAluno(aluno);
					msg.setMes(mesAtrasado);
					msg.setAno(anoSelecionado);
					msg.setMensagem("Aviso de suspensão do transporte por falta de pagamento (template faltapagmento).");
					msg.setTipo(TipoMensagem.AVISO_TRANSPORTE_SERA_SUSPENSO_AMANHA);
					msg.setCanalMensagem(CanalMensagem.WHATSAPP);
					msg.setNumeroWhats(telefone);
					mensagemAlunoService.save(msg);

					FacesContext.getCurrentInstance().addMessage(null, new FacesMessage(FacesMessage.SEVERITY_INFO, "Info",
							"Aviso de falta de pagamento enviado com sucesso para  " + telefone));
				}
			}
		} else {

			if (telefones.get(0) != null) {
				boolean enviado = EnviadorWhats.enviarWhats("faltapagmento", telefones.get(0), parametros);
				aluno.setContato1WhatsValido(enviado);

				if (enviado) {
					MensagemAluno msg = new MensagemAluno();
					msg.setAluno(aluno);
					msg.setMes(mesAtrasado);
					msg.setAno(anoSelecionado);
					msg.setMensagem("Aviso de suspensão do transporte por falta de pagamento (template faltapagmento).");
					msg.setTipo(TipoMensagem.AVISO_TRANSPORTE_SERA_SUSPENSO_AMANHA);
					msg.setCanalMensagem(CanalMensagem.WHATSAPP);
					msg.setNumeroWhats(telefones.get(0));
					mensagemAlunoService.save(msg);

					FacesContext.getCurrentInstance().addMessage(null, new FacesMessage(FacesMessage.SEVERITY_INFO, "Info",
							"Aviso de falta de pagamento enviado com sucesso para  " + telefones.get(0)));
				}
			}

			if (telefones.size() > 1 && telefones.get(1) != null) {
				boolean enviado = EnviadorWhats.enviarWhats("faltapagmento", telefones.get(1), parametros);
				aluno.setContato2WhatsValido(enviado);

				if (enviado) {
					MensagemAluno msg = new MensagemAluno();
					msg.setAluno(aluno);
					msg.setMes(mesAtrasado);
					msg.setAno(anoSelecionado);
					msg.setMensagem("Aviso de suspensão do transporte por falta de pagamento (template faltapagmento).");
					msg.setTipo(TipoMensagem.AVISO_TRANSPORTE_SERA_SUSPENSO_AMANHA);
					msg.setCanalMensagem(CanalMensagem.WHATSAPP);
					msg.setNumeroWhats(telefones.get(1));
					mensagemAlunoService.save(msg);

					FacesContext.getCurrentInstance().addMessage(null, new FacesMessage(FacesMessage.SEVERITY_INFO, "Info",
							"Aviso de falta de pagamento enviado com sucesso para  " + telefones.get(1)));
				}
			}

			if (telefones.size() > 2 && telefones.get(2) != null) {
				boolean enviado = EnviadorWhats.enviarWhats("faltapagmento", telefones.get(2), parametros);
				aluno.setContato3WhatsValido(enviado);

				if (enviado) {
					MensagemAluno msg = new MensagemAluno();
					msg.setAluno(aluno);
					msg.setMes(mesAtrasado);
					msg.setAno(anoSelecionado);
					msg.setMensagem("Aviso de suspensão do transporte por falta de pagamento (template faltapagmento).");
					msg.setTipo(TipoMensagem.AVISO_TRANSPORTE_SERA_SUSPENSO_AMANHA);
					msg.setCanalMensagem(CanalMensagem.WHATSAPP);
					msg.setNumeroWhats(telefones.get(2));
					mensagemAlunoService.save(msg);

					FacesContext.getCurrentInstance().addMessage(null, new FacesMessage(FacesMessage.SEVERITY_INFO, "Info",
							"Aviso de falta de pagamento enviado com sucesso para  " + telefones.get(2)));
				}
			}

			if (telefones.size() > 3 && telefones.get(3) != null) {
				boolean enviado = EnviadorWhats.enviarWhats("faltapagmento", telefones.get(3), parametros);
				aluno.setContato4WhatsValido(enviado);

				if (enviado) {
					MensagemAluno msg = new MensagemAluno();
					msg.setAluno(aluno);
					msg.setMes(mesAtrasado);
					msg.setAno(anoSelecionado);
					msg.setMensagem("Aviso de suspensão do transporte por falta de pagamento (template faltapagmento).");
					msg.setTipo(TipoMensagem.AVISO_TRANSPORTE_SERA_SUSPENSO_AMANHA);
					msg.setCanalMensagem(CanalMensagem.WHATSAPP);
					msg.setNumeroWhats(telefones.get(3));
					mensagemAlunoService.save(msg);

					FacesContext.getCurrentInstance().addMessage(null, new FacesMessage(FacesMessage.SEVERITY_INFO, "Info",
							"Aviso de falta de pagamento enviado com sucesso para  " + telefones.get(3)));
				}
			}

			if (telefones.size() > 4 && telefones.get(4) != null) {
				boolean enviado = EnviadorWhats.enviarWhats("faltapagmento", telefones.get(4), parametros);
				aluno.setContato5WhatsValido(enviado);

				if (enviado) {
					MensagemAluno msg = new MensagemAluno();
					msg.setAluno(aluno);
					msg.setMes(mesAtrasado);
					msg.setAno(anoSelecionado);
					msg.setMensagem("Aviso de suspensão do transporte por falta de pagamento (template faltapagmento).");
					msg.setTipo(TipoMensagem.AVISO_TRANSPORTE_SERA_SUSPENSO_AMANHA);
					msg.setCanalMensagem(CanalMensagem.WHATSAPP);
					msg.setNumeroWhats(telefones.get(4));
					mensagemAlunoService.save(msg);

					FacesContext.getCurrentInstance().addMessage(null, new FacesMessage(FacesMessage.SEVERITY_INFO, "Info",
							"Aviso de falta de pagamento enviado com sucesso para  " + telefones.get(4)));
				}
			}

			aluno.setJaTestousContatosWhats(true);
			alunoService.saveContado(aluno);
		}
	}

	private double getValor(int mesMatricula, Aluno aluno2, int anoRematricula) {
		double valor = tabelaPrecoService.getValor(mesMatricula, aluno2, anoRematricula);
		return valor;
	}
	
	public void enviarMensagemRematricula(long idAluno) {
		Aluno aluno = alunoService.findById(idAluno);
		List<Parametro> parametros = new ArrayList<Parametro>();
		parametros.add(new Parametro("name", getNomeResponsavelDevedor(aluno, anoSelecionado)));
		parametros.add(new Parametro("1", getValor(1, aluno, configuracao.getAnoRematricula()) + ""));
		parametros.add(new Parametro("2", getValor(2, aluno, configuracao.getAnoRematricula()) +""));


		List<String> telefones = aluno.contatosWhatsValido();

		if (aluno.isJaTestousContatosWhats() != null && aluno.isJaTestousContatosWhats()) {
			for (String telefone : telefones) {
			boolean enviado =	EnviadorWhats.enviarWhats("rematricula", telefone, parametros);
				if (enviado) {
					alunoService.setStatusCONVITE_ENVIADO(aluno, anoSelecionado);
				}
			}
		} else {

			if (telefones.get(0) != null) {
				boolean enviado = EnviadorWhats.enviarWhats("rematricula", telefones.get(0), parametros);
				if (enviado) {
					alunoService.setStatusCONVITE_ENVIADO(aluno, anoSelecionado);
				}
			}

			if (telefones.size() > 1 && telefones.get(1) != null) {
				boolean enviado = EnviadorWhats.enviarWhats("rematricula", telefones.get(1), parametros);
				if (enviado) {
					alunoService.setStatusCONVITE_ENVIADO(aluno, anoSelecionado);
				}
			}

			if (telefones.size() > 2 && telefones.get(2) != null) {
				boolean enviado = EnviadorWhats.enviarWhats("rematricula", telefones.get(2), parametros);
				if (enviado) {
					alunoService.setStatusCONVITE_ENVIADO(aluno, anoSelecionado);
				}
			}

			if (telefones.size() > 3 && telefones.get(3) != null) {
				boolean enviado = EnviadorWhats.enviarWhats("rematricula", telefones.get(3), parametros);
				if (enviado) {
					alunoService.setStatusCONVITE_ENVIADO(aluno, anoSelecionado);
				}
			}

			if (telefones.size() > 4 && telefones.get(4) != null) {
				boolean enviado = EnviadorWhats.enviarWhats("rematricula", telefones.get(4), parametros);
				if (enviado) {
					alunoService.setStatusCONVITE_ENVIADO(aluno, anoSelecionado);
				}
			}
		
		}
		
	}
	
	public void enviarMensagemRematricula2(long idAluno) {
		Aluno aluno = alunoService.findById(idAluno);
		List<Parametro> parametros = new ArrayList<Parametro>();
		//parametros.add(new Parametro("name", getNomeResponsavelDevedor(aluno, anoSelecionado)));
		//parametros.add(new Parametro("1", getValor(1, aluno, configuracao.getAnoRematricula()) + ""));
		//parametros.add(new Parametro("2", getValor(2, aluno, configuracao.getAnoRematricula()) +""));


		List<String> telefones = aluno.contatosWhatsValido();

		if (aluno.isJaTestousContatosWhats() != null && aluno.isJaTestousContatosWhats()) {
			for (String telefone : telefones) {
			boolean enviado =	EnviadorWhats.enviarWhats("rematricula_terceira", telefone, parametros);
				if (enviado) {
					alunoService.setStatusCONVITE_ENVIADO(aluno, anoSelecionado);
				}
			}
		} else {

			if (telefones.get(0) != null) {
				boolean enviado = EnviadorWhats.enviarWhats("rematricula_terceira", telefones.get(0), parametros);
				if (enviado) {
					alunoService.setStatusCONVITE_ENVIADO(aluno, anoSelecionado);
				}
			}

			if (telefones.size() > 1 && telefones.get(1) != null) {
				boolean enviado = EnviadorWhats.enviarWhats("rematricula_terceira", telefones.get(1), parametros);
				if (enviado) {
					alunoService.setStatusCONVITE_ENVIADO(aluno, anoSelecionado);
				}
			}

			if (telefones.size() > 2 && telefones.get(2) != null) {
				boolean enviado = EnviadorWhats.enviarWhats("rematricula_terceira", telefones.get(2), parametros);
				if (enviado) {
					alunoService.setStatusCONVITE_ENVIADO(aluno, anoSelecionado);
				}
			}

			if (telefones.size() > 3 && telefones.get(3) != null) {
				boolean enviado = EnviadorWhats.enviarWhats("rematricula_terceira", telefones.get(3), parametros);
				if (enviado) {
					alunoService.setStatusCONVITE_ENVIADO(aluno, anoSelecionado);
				}
			}

			if (telefones.size() > 4 && telefones.get(4) != null) {
				boolean enviado = EnviadorWhats.enviarWhats("rematricula_terceira", telefones.get(4), parametros);
				if (enviado) {
					alunoService.setStatusCONVITE_ENVIADO(aluno, anoSelecionado);
				}
			}
		
		}
		
	}
	
	
	public void enviarMensagemCancelamentoContrato(long idAluno) {
		Aluno aluno = alunoService.findById(idAluno);
		List<Parametro> parametros = new ArrayList<Parametro>();
		parametros.add(new Parametro("1", getNomeResponsavelDevedor(aluno, anoSelecionado)));
		parametros.add(new Parametro("2", getMes(mesAtrasado)));

		List<String> telefones = aluno.contatosWhatsValido();

		if (aluno.isJaTestousContatosWhats() != null && aluno.isJaTestousContatosWhats()) {
			for (String telefone : telefones) {
				boolean enviado = EnviadorWhats.enviarWhats("suspensao_contrato", telefone, parametros);
				if (enviado) {
					mensagemAlunoService.save(montarMensagemCancelamento(telefone));
				}
			}
		} else {

			if (telefones.get(0) != null) {
				boolean enviado = EnviadorWhats.enviarWhats("aviso_vencimento_boleto2", telefones.get(0), parametros);
				aluno.setContato1WhatsValido(enviado);

				if (enviado) {
					mensagemAlunoService.save(montarMensagemCancelamento(telefones.get(0)));
				}
			}

			if (telefones.size() > 1 && telefones.get(1) != null) {
				boolean enviado = EnviadorWhats.enviarWhats("aviso_vencimento_boleto2", telefones.get(1), parametros);
				aluno.setContato2WhatsValido(enviado);

				if (enviado) {
					mensagemAlunoService.save(montarMensagemCancelamento(telefones.get(1)));
				}
			}

			if (telefones.size() > 2 && telefones.get(2) != null) {
				boolean enviado = EnviadorWhats.enviarWhats("aviso_vencimento_boleto2", telefones.get(2), parametros);
				aluno.setContato3WhatsValido(enviado);
				if (enviado) {
					mensagemAlunoService.save(montarMensagemCancelamento(telefones.get(2)));
				}

			}

			if (telefones.size() > 3 && telefones.get(3) != null) {
				boolean enviado = EnviadorWhats.enviarWhats("aviso_vencimento_boleto2", telefones.get(3), parametros);
				aluno.setContato4WhatsValido(enviado);

				if (enviado) {
					mensagemAlunoService.save(montarMensagemCancelamento(telefones.get(3)));
				}
			}

			if (telefones.size() > 4 && telefones.get(4) != null) {
				boolean enviado = EnviadorWhats.enviarWhats("aviso_vencimento_boleto2", telefones.get(4), parametros);
				aluno.setContato5WhatsValido(enviado);

				if (enviado) {
					mensagemAlunoService.save(montarMensagemCancelamento(telefones.get(4)));
				}
			}

			aluno.setJaTestousContatosWhats(true);
			alunoService.saveContado(aluno);
		}
	}

	private MensagemAluno montarMensagemCancelamento(String telefone){
		MensagemAluno msg = new MensagemAluno();
		msg.setAluno(aluno);
		msg.setMes(mesSelecionado);
		msg.setAno(anoSelecionado);
		msg.setMensagem(
				"Olá {{1}}, devido ao NÃO pagamento do boleto de  {{2}} , conforme contrato que prevê o cancelamento do transporte 10 dias após o vencimento e a falta de retorno para tentar um acordo, a Tefamel transporte escolar está CANCELANDO o transporte."
				+"Lembramos que as parcelas NÃO pagas ficam sujeitas ao cadastro no sistema de proteção de credito (SPC) e protesto conforme contrato."
				+"Tefamel - Transporte Escolar Favo de Mel");
		msg.setTipo(TipoMensagem.AVISO_TRANSPORTE_SERA_CANCELADO_AMANHA);
		msg.setCanalMensagem(CanalMensagem.WHATSAPP);
		msg.setNumeroWhats(telefone);
		
		return msg;
	}
	
	private String getMes(int mes) {
		switch (mes) {

		case 1:
			return "Janeiro";

		case 2:
			return "Fevereiro";

		case 3:
			return "Março";

		case 4:
			return "Abril";

		case 5:
			return "Maio";

		case 6:
			return "Junho";

		case 7:
			return "Julho";

		case 8:
			return "Agosto";

		case 9:
			return "Setembro";

		case 10:
			return "Outubro";

		case 11:
			return "Novembro";

		case 12:
			return "Dezembro";

		default:
			return "erro";
		}
	}
	
	public String marcarLinha(Long id) {
		Aluno a = alunoService.findById(id);
		String cor = "";
		if (a != null) {
			if (a.getRemovido() != null && a.getRemovido()) {
				cor = "marcarLinhaVermelho";
				return cor;
			}
		}
		return cor;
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

	public Integer getMesSelecionadoRelatorio() {
		return mesSelecionadoRelatorio;
	}

	public void setMesSelecionadoRelatorio(Integer mesSelecionadoRelatorio) {
		Util.addAtributoSessao("mesSelecionadoRelatorio", mesSelecionadoRelatorio);
		this.mesSelecionadoRelatorio = mesSelecionadoRelatorio;
	}

	public String getNomeMesSelecionadoRelatorio() {
		if (mesSelecionadoRelatorio == null) return "";
		String[] meses = {"Janeiro","Fevereiro","Março","Abril","Maio","Junho",
				"Julho","Agosto","Setembro","Outubro","Novembro","Dezembro"};
		int idx = mesSelecionadoRelatorio - 1;
		return (idx >= 0 && idx < meses.length) ? meses[idx] : String.valueOf(mesSelecionadoRelatorio);
	}

	public List<PixRecebido> getPixRecebidos() {
		try {
			int mes = mesSelecionadoRelatorio != null ? mesSelecionadoRelatorio : Calendar.getInstance().get(Calendar.MONTH) + 1;
			int ano = anoSelecionado != null ? anoSelecionado : Calendar.getInstance().get(Calendar.YEAR);
			return sicoobBoletoService.consultarPixRecebidos(configuracao, mes, ano);
		} catch (Exception e) {
			return new ArrayList<PixRecebido>();
		}
	}

	public List<PedidoCancelamento> getPedidosCancelamento() {
		return relatorioService.getPedidosCancelamentoPendentes();
	}

	/** Histórico completo (confirmados + em aberto) pra tela de histórico de cancelamentos. */
	public List<PedidoCancelamento> getHistoricoCancelamentos() {
		return relatorioService.getHistoricoCancelamentos();
	}

	/** Cliente se arrependeu do cancelamento — remove o pedido pendente da fila. */
	public void descancelar(PedidoCancelamento pedido) {
		relatorioService.descancelarPedido(pedido.getId());
	}

	private List<org.escola.model.ConversaRecente> conversasRecentes = new ArrayList<org.escola.model.ConversaRecente>();

	public List<org.escola.model.ConversaRecente> getConversasRecentes() {
		return conversasRecentes;
	}

	/**
	 * Le o cache de conversas ativas do WhatsApp (tabela conversa_whatsapp_recente,
	 * mantida pelo Gerenciador a cada 15min - ver AtualizadorConversasWhatsAppFavo).
	 * Cruza o telefone com o cadastro de alunos pra mostrar o nome do responsável
	 * e da criança em vez do nome cru da Wati.
	 *
	 * Virou uma simples leitura de banco (rápida) - antes chamava a Wati direto
	 * aqui, o que levava minutos (rate limit de 10 req/10s da Wati) e podia
	 * travar a tela inteira numa requisição HTTP só.
	 */
	public void atualizarConversasRecentes() {
		List<org.escola.model.ConversaRecente> resultado = new ArrayList<org.escola.model.ConversaRecente>();
		try {
			Map<String, Aluno> mapaTelefoneAluno = new HashMap<String, Aluno>();
			Map<String, String> mapaTelefoneResponsavel = new HashMap<String, String>();
			for (Aluno a : alunoService.findAll()) {
				registrarTelefoneConversa(mapaTelefoneAluno, mapaTelefoneResponsavel, a.getContatoTelefone1(), a.getContatoNome1(), a);
				registrarTelefoneConversa(mapaTelefoneAluno, mapaTelefoneResponsavel, a.getContatoTelefone2(), a.getContatoNome2(), a);
				registrarTelefoneConversa(mapaTelefoneAluno, mapaTelefoneResponsavel, a.getContatoTelefone3(), a.getContatoNome3(), a);
				registrarTelefoneConversa(mapaTelefoneAluno, mapaTelefoneResponsavel, a.getContatoTelefone4(), a.getContatoNome4(), a);
				registrarTelefoneConversa(mapaTelefoneAluno, mapaTelefoneResponsavel, a.getContatoTelefone5(), a.getContatoNome5(), a);
			}

			SimpleDateFormat sdfExibicao = new SimpleDateFormat("dd/MM/yy HH:mm", new java.util.Locale("pt", "BR"));

			for (org.escolar.model.ConversaWhatsAppRecente cache : conversaWhatsAppRecenteService.findAll()) {
				// só mostra o que a pessoa mandou e ainda não respondemos -
				// resolvido some até chegar mensagem nova
				if (!cache.isNaoLida() || cache.isResolvido()) {
					continue;
				}
				org.escola.model.ConversaRecente cr = new org.escola.model.ConversaRecente();
				cr.setTelefone(cache.getTelefone());
				cr.setTexto(cache.getTexto());
				cr.setDataFormatada(cache.getMomento() != null ? sdfExibicao.format(cache.getMomento()) : "");
				cr.setNaoLida(cache.isNaoLida());
				cr.setMomentoOrdenacao(cache.getMomento() != null ? cache.getMomento().getTime() : 0L);

				String chave = normalizarChaveTelefone(cache.getTelefone());
				Aluno aluno = mapaTelefoneAluno.get(chave);
				String nomeResponsavel = mapaTelefoneResponsavel.get(chave);
				if (aluno != null) {
					cr.setAlunoId(aluno.getId());
					cr.setNomeAluno(aluno.getNomeAluno());
					cr.setNomeContato(nomeResponsavel != null ? nomeResponsavel : cache.getNomeContato());
				} else {
					cr.setNomeContato(cache.getNomeContato());
				}

				resultado.add(cr);
			}
		} catch (Exception e) {
			e.printStackTrace();
		}
		conversasRecentes = resultado;
	}

	/** Marca a conversa como resolvida - some da lista até chegar mensagem nova. */
	public void marcarConversaResolvida(String telefone) {
		conversaWhatsAppRecenteService.marcarResolvido(telefone, true);
		conversasRecentes.removeIf(c -> telefone.equals(c.getTelefone()));
	}

	/** Envia a resposta digitada direto pela Wati (sessão já está aberta) e,
	 *  se der certo, já marca como resolvida. */
	public void enviarMensagemRapida(org.escola.model.ConversaRecente conv) {
		if (conv.getRespostaRapida() == null || conv.getRespostaRapida().trim().isEmpty()) {
			return;
		}
		boolean ok = br.com.aaf.base.base.EnviadorWhats.enviarMensagemLivre(conv.getTelefone(), conv.getRespostaRapida());
		FacesContext ctx = FacesContext.getCurrentInstance();
		if (ok) {
			marcarConversaResolvida(conv.getTelefone());
			ctx.addMessage(null, new FacesMessage(FacesMessage.SEVERITY_INFO, "Mensagem enviada.", null));
		} else {
			ctx.addMessage(null, new FacesMessage(FacesMessage.SEVERITY_ERROR, "Não foi possível enviar a mensagem.", null));
		}
	}

	private void registrarTelefoneConversa(Map<String, Aluno> mapaAluno, Map<String, String> mapaResponsavel,
			String telefone, String nomeResponsavel, Aluno aluno) {
		String chave = normalizarChaveTelefone(telefone);
		if (chave != null) {
			mapaAluno.put(chave, aluno);
			mapaResponsavel.put(chave, nomeResponsavel);
		}
	}

	private String normalizarChaveTelefone(String telefone) {
		if (telefone == null) {
			return null;
		}
		String digitos = telefone.replaceAll("\\D", "");
		if (digitos.length() < 8) {
			return null;
		}
		return digitos.substring(digitos.length() - 8);
	}

	public StatusContratoEnum getStatusContrato() {
		return statusContrato;
	}

	public void setStatusContrato(StatusContratoEnum statusContrato) {
		this.statusContrato = statusContrato;
	}


}
