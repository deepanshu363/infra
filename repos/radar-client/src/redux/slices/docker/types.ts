export type DockerImage = {
  Id: number;
  ProductName: string;
  ProductId?: number;
  Image: string;
  Is64Bit: boolean;
  Labels: string;
  NodeKey: string;
  NodeName: string;
};

export type DockerNode = {
  DockerNodeId: number;
  Key: string;
  Name: string;
  Description: string;
};

export type DockerState = {
  product: string;
  notice: boolean;
  image: DockerImage;
  managing: boolean;
  images: DockerImage[];
  fetchingImages: boolean;
  fetchingImagesError: string;
  nodes: DockerNode[];
  fetchingNodes: boolean;
  fetchingNodesError: string;
};
