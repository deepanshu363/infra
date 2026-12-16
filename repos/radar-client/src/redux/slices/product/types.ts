export type ProductState = {
  name: string;
  id: number;
  fetching: boolean;
  error: string;
  managing: boolean;
  disabling: boolean;
};

export type FavoriteProductPayload = {
  ProductName: string;
  IsFavorite: boolean;
};
