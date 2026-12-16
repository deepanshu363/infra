using System.ComponentModel.DataAnnotations;
using System.ComponentModel.DataAnnotations.Schema;
using Microsoft.EntityFrameworkCore;

namespace RadarBackend.Models.Entities;

[Table("ComponentConfigWhitelistingExclusions")]
public record ComponentConfigWhitelistingExclusions
{
    public int Id { get; set; }
    public int ComponentConfigId { get; set; }
    public string Value { get; set; } = string.Empty;
}
