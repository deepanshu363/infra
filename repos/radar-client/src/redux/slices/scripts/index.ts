import { createSlice, PayloadAction } from '@reduxjs/toolkit';
import { initParameters } from './helpers';
import { ExecutionResult, NameValuePair, Script, ScriptsState } from './types';

export const initialState: ScriptsState = {
  // Whether the list of scripts is being loaded
  fetching: false,
  // The error that occurred while fetching the scripts
  error: '',
  // The list of available scripts
  scripts: [],
  // Whether a script is being executed
  executing: false,
  // The results of the execution of the script
  results: {
    success: [],
    error: '',
  },
  // The selected script
  scriptName: '',
  // The parameters provided for the selected script
  parameters: {},
};

export const slice = createSlice({
  name: 'scripts',
  initialState,
  reducers: {
    FETCH_SCRIPTS: state => {
      state.fetching = true;
      state.error = '';
      state.scripts = [];
      state.scriptName = '';
      state.parameters = {};
    },
    FETCH_SCRIPTS_FULFILLED: (state, action: PayloadAction<Script[]>) => {
      state.fetching = false;
      state.scripts = action.payload;
    },
    FETCH_SCRIPTS_REJECTED: (state, action: PayloadAction<string>) => {
      state.fetching = false;
      state.error = action.payload;
    },
    EXECUTE_SCRIPT: state => {
      state.executing = true;
      state.results = {
        success: [],
        error: '',
      };
    },
    EXECUTE_SCRIPT_FULFILLED: (state, action: PayloadAction<ExecutionResult[]>) => {
      state.executing = false;
      state.results = {
        success: action.payload,
        error: '',
      };
    },
    EXECUTE_SCRIPT_REJECTED: (state, action: PayloadAction<string>) => {
      state.executing = false;
      state.results = {
        success: [],
        error: action.payload,
      };
    },
    SET_SELECTED_SCRIPT: (state, action: PayloadAction<string>) => {
      state.scriptName = action.payload;
      state.parameters = initParameters(state.scripts, action.payload);
    },
    SET_PARAMETER_VALUE: (state, action: PayloadAction<NameValuePair>) => {
      state.parameters[action.payload.Name] = action.payload.Value;
    },
    SET_SCRIPTS_STEP: (state, action: PayloadAction<number>) => {
      if (action.payload === 0) {
        state.scriptName = '';
        state.parameters = {};
      }
      state.results = {
        success: [],
        error: '',
      };
    },
    RESET_SCRIPTS: () => initialState,
  },
});

export const {
  FETCH_SCRIPTS,
  FETCH_SCRIPTS_FULFILLED,
  FETCH_SCRIPTS_REJECTED,
  EXECUTE_SCRIPT,
  EXECUTE_SCRIPT_FULFILLED,
  EXECUTE_SCRIPT_REJECTED,
  SET_SELECTED_SCRIPT,
  SET_PARAMETER_VALUE,
  SET_SCRIPTS_STEP,
  RESET_SCRIPTS,
} = slice.actions;

export default slice.reducer;
