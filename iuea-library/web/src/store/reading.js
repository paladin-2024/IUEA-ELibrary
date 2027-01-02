import { create } from 'zustand';
import { persist } from 'zustand/middleware';

/** How pages look on this device, and where guests stopped. Signed-in readers keep their place on the server. */
const useReading = create(persist((set) => ({
  size: 19,
  paper: 'white',
  face: 'serif',
  places: {},
  setLook: (look) => set(look),
  setPlace: (id, percent) => set((s) => ({ places: { ...s.places, [id]: percent } })),
}), { name: 'usomi_reading' }));

export default useReading;
