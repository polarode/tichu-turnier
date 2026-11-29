package mittag.core.domain

/**
 * Who is acting on a Circle: an [Account], which reaches a Circle as Owner or Circle Admin, or a
 * [SharedLoginActor], which reaches only the one Circle its Shared Login belongs to (glossary: Shared Login).
 */
sealed interface Actor
