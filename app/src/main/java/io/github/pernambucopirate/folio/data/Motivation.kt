package io.github.pernambucopirate.folio.data

import io.github.pernambucopirate.folio.i18n.tr

import java.time.LocalDate

object Motivation {

    private val tips = listOf(
        tr("Só mais uma página. Depois, quem sabe, mais uma."),
        tr("Dez minutos por dia viram dezenas de livros por ano."),
        tr("Deixe o livro à vista: o hábito começa no que você enxerga."),
        tr("Ler antes de dormir é o melhor jeito de desligar a cabeça."),
        tr("Não precisa ser muito. Precisa ser todo dia."),
        tr("Leve um livro na bolsa — fila também é lugar de leitura."),
        tr("Abandonar um livro chato é permitido. Parar de ler, não."),
        tr("Troque uma rolagem de feed por um capítulo hoje."),
        tr("Cada página lida é uma vitória registrada aqui."),
        tr("Livro bom é aquele que faz você perder a hora."),
        tr("Comece pelo capítulo de hoje; o resto vem depois."),
        tr("Uma meta pequena cumprida vale mais que uma enorme esquecida."),
    )

    fun tipOfTheDay(today: LocalDate = LocalDate.now()): String =
        tips[(today.toEpochDay() % tips.size).toInt().let { if (it < 0) it + tips.size else it }]

    /** Mensagem principal da tela inicial, de acordo com o momento do leitor. */
    fun headline(e: StatsEngine): String {
        val reading = e.data.books.filter { it.status == ReadingStatus.READING && it.totalPages > 0 }
        val nearEnd = reading.filter { it.percent >= 85 && it.pagesLeft > 0 }.minByOrNull { it.pagesLeft }
        val left = (e.goal - e.todayPages).coerceAtLeast(0)
        return when {
            e.data.books.isEmpty() -> tr("Adicione seu primeiro livro e comece a registrar suas leituras.")
            nearEnd != null && nearEnd.pagesLeft <= e.goal * 2 ->
                tr("Faltam só {0} para terminar \"{1}\"!", Fmt.pages(nearEnd.pagesLeft), nearEnd.title)
            e.todayPages >= e.goal * 2 -> tr("Você leu o dobro da meta hoje. Que dia! 🚀")
            e.todayPages >= e.goal -> tr("Meta do dia batida! 🎉 Cada página a mais é bônus.")
            e.todayPages > 0 -> tr("Faltam {0} para a meta de hoje. Você consegue!", Fmt.pages(left))
            e.currentStreak > 0 -> tr("Sua sequência de {0} está esperando por você. Leia pelo menos uma página hoje!", Fmt.days(e.currentStreak))
            reading.isEmpty() -> tr("Escolha um livro da estante e comece uma nova leitura.")
            else -> tr("Que tal começar uma nova sequência hoje? {0} já bastam.", Fmt.pages(e.goal))
        }
    }

    fun challengeMessage(c: YearChallenge): String = when {
        c.done >= c.goal -> tr("Meta de {0} batida! Tudo que vier agora é bônus. 🏆", c.year)
        c.ahead >= 0.5 -> tr("Você está {0} livro(s) à frente do ritmo. Excelente!", Fmt.decimal(c.ahead, 1))
        c.ahead <= -0.5 -> {
            val perBook = if (c.remaining > 0) c.daysLeft / c.remaining else 0
            if (perBook > 0) tr("Leia 1 livro a cada ~{0} para bater a meta.", Fmt.days(perBook)) else tr("Reta final! Cada página conta.")
        }
        else -> tr("No ritmo certo para bater a meta. Continue assim!")
    }

    /** Título e texto da notificação diária (null = não precisa lembrar). */
    fun reminder(e: StatsEngine): Pair<String, String>? {
        if (e.todayPages >= e.goal) return null
        val book = e.data.books.filter { it.status == ReadingStatus.READING }.maxByOrNull { it.percent }
        val bookPart = book?.let { tr(" Você está em {0} de \"{1}\".", it.percentText, it.title) } ?: ""
        return when {
            e.currentStreak > 0 && !e.readToday ->
                tr("🔥 Não perca sua sequência de {0}!", Fmt.days(e.currentStreak)) to tr("Algumas páginas hoje mantêm o fogo aceso.{0}", bookPart)
            e.todayPages > 0 ->
                tr("Quase lá! 📖") to tr("Faltam {0} para a meta de hoje.{1}", Fmt.pages(e.goal - e.todayPages), bookPart)
            else ->
                tr("Hora da leitura 📖") to tr("Sua meta de hoje é {0}.{1}", Fmt.pages(e.goal), bookPart)
        }
    }
}
