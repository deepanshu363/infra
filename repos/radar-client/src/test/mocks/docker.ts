import { DockerImage, DockerNode } from '../../redux/slices/docker/types';

export const mock_docker_nodes: DockerNode[] = [
  {
    DockerNodeId: 1,
    Key: 'centos',
    Name: 'Default',
    Description: 'Default host node type',
  },
  {
    DockerNodeId: 2,
    Key: 'redhat',
    Name: 'Red Hat',
    Description: 'Red hat node',
  },
];

export const mock_docker_images: DockerImage[] = [
  {
    Id: 1,
    ProductName: 'test product 1',
    ProductId: 1,
    Image: 'test image 1',
    Is64Bit: true,
    Labels: 'test labels 1',
    NodeKey: 'centos',
    NodeName: 'Default',
  },
  {
    Id: 2,
    ProductName: '',
    ProductId: undefined,
    Image: 'test image 2',
    Is64Bit: false,
    Labels: 'test labels 2',
    NodeKey: 'centos',
    NodeName: 'Default',
  },
];
