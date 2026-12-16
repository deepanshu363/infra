import { createAction } from '@reduxjs/toolkit';

/**
 * Opens a URL in a new browser tab
 */
export const OPEN_URL = createAction<string>('OPEN_URL');

/**
 * Navigates to another page
 */
export const NAVIGATE = createAction<string>('NAVIGATE');

/**
 * Opens a URL from the dependency graph modal in a new browser tab.
 * This is not the right place for this action, but the rest of the build
 * section has not been ported to TypeScript and we need typings to be
 * able to remap this action to the above OPEN_URL after resolving
 * the URL in redux.
 */
export const OPEN_DEPENDENCY_GRAPH_URL = createAction<number>('OPEN_DEPENDENCY_GRAPH_URL');
