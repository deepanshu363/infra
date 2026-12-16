import { createSlice, PayloadAction } from '@reduxjs/toolkit';
import { BannerSettings, CommonState, HoveredState } from './types';

export const initialState: CommonState = {
  banner: {
    variant: 'info',
    message: '',
    open: false,
  },
  hovered: {
    previous: false,
    next: false,
    reload: false,
    support: false,
    theme: false,
    favorite: false,
  },
};

export const slice = createSlice({
  name: 'common',
  initialState,
  reducers: {
    FETCH_BANNER: () => {},
    FETCH_BANNER_FULFILLED: (state, action: PayloadAction<BannerSettings>) => {
      const message = action.payload.RADAR_BANNER.trim().toLowerCase();
      if (message !== '' && message !== 'false') {
        state.banner.open = true;
        state.banner.message = action.payload.RADAR_BANNER;
        const variant = action.payload.RADAR_BANNER_TYPE;
        if (variant == 'success' || variant == 'warning' || variant == 'danger') {
          state.banner.variant = variant;
        } else {
          state.banner.variant = 'info';
        }
      }
    },
    FETCH_BANNER_REJECTED: (state, _: PayloadAction<string>) => {
      state.banner.message = '';
      state.banner.open = false;
    },
    DISMISS_BANNER: state => {
      state.banner.open = false;
    },
    HOVER_ON: (state, action: PayloadAction<keyof HoveredState>) => {
      state.hovered[action.payload] = true;
    },
    HOVER_OFF: (state, action: PayloadAction<keyof HoveredState>) => {
      state.hovered[action.payload] = false;
    },
  },
});

export const {
  FETCH_BANNER,
  FETCH_BANNER_FULFILLED,
  FETCH_BANNER_REJECTED,
  DISMISS_BANNER,
  HOVER_ON,
  HOVER_OFF,
} = slice.actions;

export default slice.reducer;
