export type HoveredState = {
  previous: boolean;
  next: boolean;
  reload: boolean;
  theme: boolean;
  support: boolean;
  favorite: boolean;
};

export type CommonState = {
  banner: {
    variant: 'info' | 'success' | 'warning' | 'danger';
    message: string;
    open: boolean;
  };
  hovered: HoveredState;
};

export type BannerSettings = {
  RADAR_BANNER: string;
  RADAR_BANNER_TYPE: string;
};
