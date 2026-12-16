import { executeScriptEpic } from './executeScriptEpic';
import { fetchScriptsEpic } from './fetchScriptsEpic';

export const scriptsEpics = [executeScriptEpic, fetchScriptsEpic];
