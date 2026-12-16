using System.Linq.Expressions;
using RadarBackend.Extensions.Filter.FilterCriteria;

namespace RadarBackend.Extensions.Filter.Interfaces
{
    /// <summary>
    /// <see cref="BaseFilterCriteria{T}" />
    /// </summary>
    public interface IFilterCriteria
    {
        void SetProperty(Expression property);
        Expression Apply(string criteria);
        Type GetUnderlyingType();
        bool IsNullable();
    }
}
