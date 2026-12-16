import { createImageEpic } from './createImageEpic';
import { deleteImageEpic } from './deleteImageEpic';
import { fetchImagesEpic } from './fetchImagesEpic';
import { fetchNodesEpic } from './fetchNodesEpic';
import { loadNodesEpic, loadProductsEpic } from './loadFormDataEpics';
import { toastEpics } from './toastEpics';
import { updateImageEpic } from './updateImageEpic';

export const dockerEpics = [
  createImageEpic,
  deleteImageEpic,
  fetchImagesEpic,
  fetchNodesEpic,
  loadNodesEpic,
  loadProductsEpic,
  updateImageEpic,
  ...toastEpics,
];
