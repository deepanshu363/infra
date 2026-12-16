using System.Linq.Expressions;
using RadarBackend.Extensions.Filter.Handlers;

namespace RadarBackend.Extensions.Filter.Interfaces
{
    /// <summary>
    /// <see cref="GenericFilterCriteriaHandler"/>
    /// <see cref="StringFilterCriteriaHandler"/>
    /// </summary>
    public interface IFilterCriteriaHandler
    {
        Expression Handle(Expression property, string criteria);
    }
}
