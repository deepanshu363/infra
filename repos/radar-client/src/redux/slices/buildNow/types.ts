export type BuildNowState = {
  id: number;
  multibranch: boolean;
  branch: string;
  parameters: { [key: string]: string };
  building: boolean;
  error: string;
  url: string;
};
