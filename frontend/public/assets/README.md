# Sound effects

Drop audio files here (served at `/assets/<name>`). The game looks for these
filenames — any that are missing simply play nothing, so add only the ones you
want:

| File | Plays when |
| --- | --- |
| `draw.mp3` | you draw from the stock or discard pile |
| `discard.mp3` | you discard a card |
| `meld.mp3` | you confirm a meld |
| `layoff.mp3` | you lay a card off onto a meld |
| `swap.mp3` | you swap a card for a joker |
| `turn.mp3` | it becomes your turn |
| `message.mp3` | a quick message popup appears |
| `round-end.mp3` | a round ends (standings shown) |
| `win.mp3` | the game ends |
| `error.mp3` | a move is rejected |

`.mp3` is assumed by the filenames above; if you use a different format, rename
the references in `src/app/services/audio.service.ts`. Mute is toggled with the
🔊 button in the table header (state is remembered per browser).
