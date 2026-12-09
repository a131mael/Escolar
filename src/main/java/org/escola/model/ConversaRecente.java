package org.escola.model;

import java.io.Serializable;

public class ConversaRecente implements Serializable {

	private static final long serialVersionUID = 1L;

	private String telefone;
	private String nomeContato;
	private String texto;
	private String dataFormatada;
	private boolean naoLida;
	private Long alunoId;
	private String nomeAluno;
	private long momentoOrdenacao;
	private String respostaRapida;

	public String getTelefone() {
		return telefone;
	}

	public void setTelefone(String telefone) {
		this.telefone = telefone;
	}

	public String getNomeContato() {
		return nomeContato;
	}

	public void setNomeContato(String nomeContato) {
		this.nomeContato = nomeContato;
	}

	public String getTexto() {
		return texto;
	}

	public void setTexto(String texto) {
		this.texto = texto;
	}

	public String getDataFormatada() {
		return dataFormatada;
	}

	public void setDataFormatada(String dataFormatada) {
		this.dataFormatada = dataFormatada;
	}

	public boolean isNaoLida() {
		return naoLida;
	}

	public void setNaoLida(boolean naoLida) {
		this.naoLida = naoLida;
	}

	public Long getAlunoId() {
		return alunoId;
	}

	public void setAlunoId(Long alunoId) {
		this.alunoId = alunoId;
	}

	public String getNomeAluno() {
		return nomeAluno;
	}

	public void setNomeAluno(String nomeAluno) {
		this.nomeAluno = nomeAluno;
	}

	public long getMomentoOrdenacao() {
		return momentoOrdenacao;
	}

	public void setMomentoOrdenacao(long momentoOrdenacao) {
		this.momentoOrdenacao = momentoOrdenacao;
	}

	public String getRespostaRapida() {
		return respostaRapida;
	}

	public void setRespostaRapida(String respostaRapida) {
		this.respostaRapida = respostaRapida;
	}
}
