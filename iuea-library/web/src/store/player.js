import { create } from 'zustand';
import api from '../services/api';

/** One audio element for the whole site, so an episode keeps playing from page to page. */
const audio = typeof Audio === 'undefined' ? null : new Audio();

const usePlayer = create((set, get) => ({
  show: null,
  episode: null,
  playing: false,
  time: 0,
  length: 0,
  play(show, episode) {
    if (get().episode?.audioUrl === episode.audioUrl) return get().toggle();
    set({ show, episode, time: 0, length: episode.duration ?? 0 });
    audio.src = episode.audioUrl;
    audio.play().catch(() => {}); // the error event below reports real failures
    api.post(`/podcasts/${show.id}/play`).catch(() => {});
  },
  toggle: () => (audio.paused ? audio.play().catch(() => {}) : audio.pause()),
  seek: (time) => { audio.currentTime = time; set({ time }); },
  close() { audio.pause(); audio.removeAttribute('src'); set({ show: null, episode: null, playing: false }); },
}));

if (audio) {
  audio.addEventListener('play', () => usePlayer.setState({ playing: true }));
  audio.addEventListener('pause', () => usePlayer.setState({ playing: false }));
  audio.addEventListener('timeupdate', () => usePlayer.setState({ time: audio.currentTime }));
  audio.addEventListener('durationchange', () => Number.isFinite(audio.duration) && usePlayer.setState({ length: audio.duration }));
  audio.addEventListener('error', () => audio.getAttribute('src') && usePlayer.setState({ playing: false, failed: Date.now() }));
}

export default usePlayer;
