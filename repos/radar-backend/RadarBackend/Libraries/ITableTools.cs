using RadarBackend.Models.Local.Build;

namespace RadarBackend.Libraries
{
    public interface ITableTools<TSource, TSink>
    {
        IEnumerable<TSink> Process(IQueryable<TSource> query, TableDisplayRequest request);
        IQueryable<TSource> Filter(IQueryable<TSource> query, IEnumerable<Filter> filters);
        IQueryable<TSource> Sort(IQueryable<TSource> query, string sortColumn, bool sortAscending);
        IQueryable<TSource> Paginate(IQueryable<TSource> query, int skip, int take);
        int Count(IQueryable<TSource> query, TableDisplayRequest request);
        IEnumerable<TableColumn> Columns();
        IEnumerable<TSink> Format(IEnumerable<TSource> rows);
        TSink Format(TSource row);
        string DefaultSortColumn();
        bool DefaultSortDirection();
    }
}
