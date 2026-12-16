import { NavigationNode } from '../../redux/slices/navigation/types';

const versions: NavigationNode[] = [
  {
    shortName: '1.0.0',
    longName: '1.0.0',
    isFavorite: false,
  },
  {
    shortName: '2.0.0',
    longName: '2.0.0',
    isFavorite: false,
  },
];

export const mock_navigation: NavigationNode[] = [
  {
    shortName: 'test_product_1',
    longName: 'test product 1',
    isFavorite: false,
    children: [
      {
        shortName: 'test_component_1',
        longName: 'test component 1',
        isFavorite: false,
        children: versions,
      },
    ],
  },
  {
    shortName: 'test_product_2',
    longName: 'test product 2',
    isFavorite: false,
    children: [
      {
        shortName: 'test_component_2',
        longName: 'test component 2',
        isFavorite: false,
        children: versions,
      },
    ],
  },
  {
    shortName: 'test_product_3',
    longName: 'test product 3',
    isFavorite: false,
    children: [
      {
        shortName: 'test_component_3',
        longName: 'test component 3',
        isFavorite: false,
        children: versions,
      },
    ],
  },
  {
    shortName: 'test_product_4',
    longName: 'test product 4',
    isFavorite: false,
    children: [
      {
        shortName: 'test_component_4',
        longName: 'test component 4',
        isFavorite: false,
        children: versions,
      },
    ],
  },
];
