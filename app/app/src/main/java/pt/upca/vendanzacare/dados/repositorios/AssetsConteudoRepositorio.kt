package pt.upca.vendanzacare.dados.repositorios

import android.content.Context
import pt.upca.vendanzacare.dados.Conteudo
import pt.upca.vendanzacare.dados.ListaConteudo
import pt.upca.vendanzacare.dominio.Modulo
import pt.upca.vendanzacare.dominio.Pergunta
import pt.upca.vendanzacare.dominio.repositorios.ConteudoRepositorio

/**
 * Asset-backed [ConteudoRepositorio].
 *
 * Reads the bundled JSON files once per process so the UI never touches `Context.assets` or `dados.Conteudo`.
 */
class AssetsConteudoRepositorio(private val context: Context) : ConteudoRepositorio {

    private val cache: ListaConteudo by lazy { Conteudo.ler(context) }

    override fun modulos(): List<Modulo> = cache.modulos

    override fun modulo(id: String): Modulo? = cache.modulo(id)

    override fun perguntas(): List<Pergunta> = cache.perguntas
}
