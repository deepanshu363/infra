import { BuildNowState } from './types';
import { createSlice, PayloadAction } from '@reduxjs/toolkit';
import { FETCH_PARAMETERS_FULFILLED } from '../jobs';
import { KeyValuePair } from '../../../types/kvp';
import { Job } from '../jobs/types';

export const initialState: BuildNowState = {
  // The selected job id
  id: 0,
  // Whether the job is multibranch
  multibranch: false,
  // The selected branch
  branch: '',
  // The parameter values
  parameters: {},
  // Whether a build is being triggered
  building: false,
  // The error that occurred while triggering the build
  error: '',
  // The url of the Jenkins job that was triggered
  url: '',
};

export const slice = createSlice({
  name: 'buildNow',
  initialState,
  reducers: {
    SET_SELECTED_JOB: (state, action: PayloadAction<Job>) => {
      state.id = action.payload.Id;
      state.multibranch = action.payload.Type === 'mb pipeline';
    },
    SET_SELECTED_BRANCH: (state, action: PayloadAction<string>) => {
      state.branch = action.payload;
    },
    SET_PARAMETER_VALUE: (state, action: PayloadAction<KeyValuePair>) => {
      state.parameters[action.payload.Key] = action.payload.Value;
    },
    SET_BUILD_NOW_STEP: (state, action: PayloadAction<number>) => {
      state.error = '';
      state.url = '';
      if (action.payload <= 1) {
        state.branch = '';
      }
      if (action.payload === 0) {
        state.id = 0;
      }
    },
    BUILD_NOW: state => {
      state.building = true;
      state.error = '';
      state.url = '';
    },
    BUILD_NOW_FULFILLED: (state, action: PayloadAction<string>) => {
      state.building = false;
      state.url = action.payload;
    },
    BUILD_NOW_REJECTED: (state, action: PayloadAction<string>) => {
      state.building = false;
      state.error = action.payload;
    },
    RESET_BUILD_NOW: () => initialState,
  },
  extraReducers: builder => {
    /**
     * Set the default values when the list of parameters is loaded.
     */
    builder.addCase(FETCH_PARAMETERS_FULFILLED, (state, action) => {
      state.parameters = action.payload.reduce(
        (accumulator, next) => {
          accumulator[next.name] = next.default || '';
          return accumulator;
        },
        {} as { [key: string]: string },
      );
    });
  },
});

export const {
  SET_SELECTED_JOB,
  SET_SELECTED_BRANCH,
  SET_PARAMETER_VALUE,
  SET_BUILD_NOW_STEP,
  RESET_BUILD_NOW,
  BUILD_NOW,
  BUILD_NOW_FULFILLED,
  BUILD_NOW_REJECTED,
} = slice.actions;

export default slice.reducer;
