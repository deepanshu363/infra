import { buildNowEpic } from './buildNowEpic';
import { loadBranchesEpics } from './loadBranchesEpics';
import { loadParametersEpic } from './loadParametersEpic';

export const buildNowEpics = [buildNowEpic, ...loadBranchesEpics, loadParametersEpic];
