import { fetchBuildEpic } from './fetchBuildEpic';
import { fetchCoverageEpic } from './fetchCoverageEpic';
import { fetchCoverityEpic } from './fetchCoverityEpic';
import { fetchDependenciesEpic } from './fetchDependenciesEpic';
import { fetchGraphEpic } from './fetchGraphEpic';
import { fetchInteropEpic } from './fetchInteropEpic';
import { fetchMilestonesEpic } from './fetchMilestonesEpic';
import { fetchParametersEpic } from './fetchParametersEpic';
import { fetchPromotionsEpic } from './fetchPromotionsEpic';
import { fetchProtexEpic } from './fetchProtexEpic';
import { fetchQwietAiEpic } from './fetchQwietAiEpic';
import { fetchRecordEpic } from './fetchRecordEpic';
import { fetchTestsEpic } from './fetchTestsEpic';
import { fetchVerdirEpic } from './fetchVerdirEpic';
import { loadAllDataEpics } from './loadAllDataEpics';
import { toastEpics } from './toastEpics';
import { openDependencyGraphUrlEpic } from './openDependencyGraphUrlEpic';
import { reloadDataEpics } from './reloadDataEpics';
import { retainEpic } from './retainEpic';
import { retainResponseEpic } from './retainResponseEpic';
import { rescheduleAvScanEpic } from './rescheduleAvScanEpic';
import { updateMilestoneEpic } from './updateMilestoneEpic';

export const buildEpics = [
  fetchBuildEpic,
  fetchCoverageEpic,
  fetchCoverityEpic,
  fetchDependenciesEpic,
  fetchGraphEpic,
  fetchInteropEpic,
  fetchMilestonesEpic,
  fetchParametersEpic,
  fetchPromotionsEpic,
  fetchProtexEpic,
  fetchQwietAiEpic,
  fetchRecordEpic,
  fetchTestsEpic,
  fetchVerdirEpic,
  openDependencyGraphUrlEpic,
  retainEpic,
  retainResponseEpic,
  rescheduleAvScanEpic,
  updateMilestoneEpic,
  ...loadAllDataEpics,
  ...toastEpics,
  ...reloadDataEpics,
];
