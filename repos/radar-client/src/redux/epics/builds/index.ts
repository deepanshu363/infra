import { fetchBuildsEpic } from './fetchBuildsEpic';
import { toastEpic } from './toastEpic';
import { updateBuildsEpic } from './updateBuildsEpic';

export const buildsEpics = [fetchBuildsEpic, toastEpic, updateBuildsEpic];
