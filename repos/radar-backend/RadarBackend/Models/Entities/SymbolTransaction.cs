using System;
using System.Collections.Generic;
using System.ComponentModel.DataAnnotations;
using System.ComponentModel.DataAnnotations.Schema;
using Microsoft.EntityFrameworkCore;

namespace RadarBackend.Models.Entities;

[Table("SymbolTransaction")]
public partial class SymbolTransaction
{
    [Key]
    public int Id { get; set; }

    public int BomId { get; set; }

    [StringLength(10)]
    public string TransactionId { get; set; } = null!;

    [ForeignKey("BomId")]
    [InverseProperty("SymbolTransactions")]
    public virtual Bom Bom { get; set; } = null!;
}
