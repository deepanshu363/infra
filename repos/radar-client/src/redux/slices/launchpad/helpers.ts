import {
  Component,
  ComponentForm,
  Milestone,
  Product,
  ProductForm,
  Version,
  VersionForm,
} from './types';
import { RootState } from '../../store';
import { versionSort } from '../../../utilities/versionSort';

/**
 * Returns the product id, if it's active, empty string otherwise.
 * Collects the active flag from the list of products loaded from the server,
 * not the product form (where it could have been changed by the user).
 *
 * @param state The root redux state
 * @returns The product id, if it's active, empty string otherwise
 */
export const getActiveProductId = (state: RootState) => {
  const id = state.launchpad.product.id;
  const active = state.launchpad.products.find(c => String(c.ProductID) === id)?.Active;
  if (active) {
    return id;
  } else {
    return '';
  }
};

/**
 * Returns the component id, if it's active, empty string otherwise.
 * Collects the active flag from the list of components loaded from the server,
 * not the component form (where it could have been changed by the user).
 *
 * @param state The root redux state
 * @returns The component id, if it's active, empty string otherwise
 */
export const getActiveComponentId = (state: RootState) => {
  const id = state.launchpad.component.id;
  const active = state.launchpad.components.find(c => String(c.Id) === id)?.Active;
  if (active) {
    return id;
  } else {
    return '';
  }
};

export const mapProductToForm = (product?: Product): ProductForm => {
  if (!product) {
    return {
      id: '',
      shortName: '',
      longName: '',
      active: true,
      user_warned: false,
    };
  } else {
    return {
      id: String(product.ProductID),
      shortName: product.ProductShortName,
      longName: product.ProductLongName,
      active: product.Active,
      user_warned: false,
    };
  }
};

export const mapComponentToForm = (
  milestones: Milestone[],
  productId: number,
  component?: Component,
): ComponentForm => {
  if (!component) {
    return {
      productId,
      id: '',
      shortName: '',
      longName: '',
      whitelistingMilestone: 0,
      whitelistingPromotionState: null,
      active: true,
      whitelistingExclusions: [''],
    };
  } else {
    const getMilestoneId = (ps: number | null) =>
      milestones.find(m => m.PromotionState === ps)?.BuildMileStoneId ?? 0;
    return {
      productId,
      id: String(component.Id),
      shortName: component.ShortName,
      longName: component.LongName,
      whitelistingMilestone: getMilestoneId(component.WhitelistingPromotionState),
      whitelistingPromotionState: component.WhitelistingPromotionState,
      active: component.Active,
      whitelistingExclusions: Boolean(component.WhitelistingExclusions)
        ? component.WhitelistingExclusions
        : [''],
    };
  }
};

export const mapVersionToForm = (version?: Version): VersionForm => {
  if (!version) {
    return {
      id: '',
      active: true,
    };
  } else {
    return {
      id: String(version.ComponentID),
      active: version.Active,
      nextBuildNumber: version.NextBuildNumber,
    };
  }
};

export const getComponents = (product?: Product): Component[] => {
  if (!product) {
    return [];
  } else {
    return product.ComponentConfigs.sort((a, b) => a.LongName.localeCompare(b.LongName));
  }
};

export const getVersions = (product?: Product, component?: Component): Version[] => {
  if (!product || !component) {
    return [];
  } else {
    return product.Components.filter(c => c.ComponentConfigId === component.Id).sort(
      versionSort(c => c.ComponentVersion),
    );
  }
};

export const sortProducts = (products: Product[]) => {
  products.sort((a, b) => a.ProductLongName.localeCompare(b.ProductLongName));
  products.map(product => {
    product.Components = product.Components.sort(versionSort(c => c.ComponentVersion));
    return product;
  });
  return products;
};

export const sortMilestones = (milestones: Milestone[]) =>
  milestones.sort((a, b) => a.PromotionState - b.PromotionState);
