/**
 * Custom hook to get the page size or top of the page offset
 */
export const usePageSize = () => {
  // 47 is the height of the <Header />
  const top = 47;
  const height = `calc(100vh - ${top}px)`;
  return {
    top,
    height,
  };
};
