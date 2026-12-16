export type PathState = {
  open: boolean;
  hidden: boolean;
};

export type PathsState = {
  [name: string]: PathState;
};

export type AllPathStates = {
  current: 'default' | 'filtered';
  default: PathsState;
  filtered: PathsState;
};

export type NavigationNode = {
  shortName: string;
  longName: string;
  isFavorite: boolean;
  children?: NavigationNode[];
};

export type NavigationState = {
  fetching: boolean;
  data: NavigationNode[];
  haveNodes: boolean;
  error: string;
  width: number;
  activePath: string;
  filter: string;
  filterError: boolean;
  paths: AllPathStates;
  open: boolean;
  favorites: boolean;
};

export type PathStatePayload = {
  path: string;
  state: boolean;
};
