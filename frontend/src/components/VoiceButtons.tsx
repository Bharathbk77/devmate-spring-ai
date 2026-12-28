import { useEffect, useRef, useState } from 'react'

/** The parts of the browser's speech recognition that are used here. TypeScript does not ship them all. */
interface Recognition {
  lang: string
  onresult: ((event: { results: ArrayLike<ArrayLike<{ transcript: string }>> }) => void) | null
  onerror: ((event: { error: string }) => void) | null
  onend: (() => void) | null
  start(): void
  abort(): void
  stop(): void
}

type RecognitionClass = new () => Recognition

function findRecognition(): RecognitionClass | undefined {
  const browser = window as unknown as Record<string, RecognitionClass | undefined>
  return browser.SpeechRecognition ?? browser.webkitSpeechRecognition
}

/** Turns speech into text. Not shown in browsers without speech recognition, such as Firefox. */
export function MicButton({ onText, onError }: { onText: (text: string) => void; onError: (message: string) => void }) {
  const [listening, setListening] = useState(false)
  const recognition = useRef<Recognition | null>(null)

  useEffect(() => () => recognition.current?.abort(), [])

  const RecognitionImpl = findRecognition()
  if (!RecognitionImpl) return null

  function toggle() {
    if (listening) {
      recognition.current?.stop()
      return
    }
    const current = new RecognitionImpl!()
    current.lang = navigator.language
    current.onresult = (event) => onText(Array.from(event.results, (result) => result[0].transcript).join(' ').trim())
    current.onerror = ({ error }) => {
      if (error === 'not-allowed') onError('Allow the microphone in your browser to use voice input.')
      else if (error !== 'aborted' && error !== 'no-speech') onError('Voice input failed. Please try again.')
    }
    current.onend = () => setListening(false)
    recognition.current = current
    current.start()
    setListening(true)
  }

  return (
    <button type="button" className="secondary" aria-pressed={listening} onClick={toggle}>
      {listening ? 'Listening…' : 'Speak'}
    </button>
  )
}

/** Code is left out, because it is hard to follow when read aloud. */
function toSpeech(markdown: string) {
  return markdown
    .replace(/```[\s\S]*?(```|$)/g, ' Code example. ')
    .replace(/\[([^\]]+)\]\([^)]*\)/g, '$1')
    .replace(/[*_`#>|]/g, '')
}

export function ReadAloudButton({ text }: { text: string }) {
  const [speaking, setSpeaking] = useState(false)
  const speakingNow = useRef(false)

  useEffect(
    () => () => {
      if (speakingNow.current) window.speechSynthesis.cancel()
    },
    [],
  )

  if (!('speechSynthesis' in window)) return null

  function update(value: boolean) {
    speakingNow.current = value
    setSpeaking(value)
  }

  function toggle() {
    // Also stops another answer that is being read
    window.speechSynthesis.cancel()
    if (speaking) {
      update(false)
      return
    }
    const speech = new SpeechSynthesisUtterance(toSpeech(text))
    speech.onend = () => update(false)
    speech.onerror = () => update(false)
    window.speechSynthesis.speak(speech)
    update(true)
  }

  return (
    <button type="button" className="secondary small" onClick={toggle}>{speaking ? 'Stop reading' : 'Read aloud'}</button>
  )
}
