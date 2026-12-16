import { createCertificateEpic } from './createCertificateEpic';
import { createConfigEpic } from './createConfigEpic';
import { createServiceEpic } from './createServiceEpic';
import { createTypeEpic } from './createTypeEpic';
import { deleteCertificateEpic } from './deleteCertificateEpic';
import { deleteConfigEpic } from './deleteConfigEpic';
import { deleteServiceEpic } from './deleteServiceEpic';
import { deleteTypeEpic } from './deleteTypeEpic';
import { fetchDataEpic } from './fetchDataEpic';
import { toastEpics } from './toastEpics';
import { updateCertificateEpic } from './updateCertificateEpic';
import { updateConfigEpic } from './updateConfigEpic';
import { updatePipelineEpics } from './updatePipelineCodeEpic';
import { updateServiceEpic } from './updateServiceEpic';
import { updateTypeEpic } from './updateTypeEpic';

export const signingEpics = [
  createCertificateEpic,
  createConfigEpic,
  createServiceEpic,
  createTypeEpic,
  deleteCertificateEpic,
  deleteConfigEpic,
  deleteServiceEpic,
  deleteTypeEpic,
  fetchDataEpic,
  updateCertificateEpic,
  updateConfigEpic,
  updateServiceEpic,
  updateTypeEpic,
  ...updatePipelineEpics,
  ...toastEpics,
];
