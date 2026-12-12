"""Read the expression syntax emitted by the scientific SDK without evaluating Python source."""
import ast
import operator

import numpy as np
import sympy as sp

FUNCTIONS = {k: getattr(sp, k) for k in ("sin", "cos", "tan", "log", "exp", "sqrt", "tanh",
                                          "sinh", "cosh", "asinh", "acosh", "atan", "Abs", "cot", "sign")}
FUNCTIONS.update(abs=sp.Abs, log1p=lambda x: sp.log(1+x), expm1=lambda x: sp.exp(x)-1)


OPS = {ast.Add: operator.add, ast.Sub: operator.sub, ast.Mult: operator.mul,
       ast.Div: operator.truediv, ast.Pow: operator.pow}


def parse_formula(text, names, functions, number):
    text = text.strip().replace("^", "**")

    def read(node):
        if isinstance(node, ast.Constant) and type(node.value) in (int, float):
            return number(ast.get_source_segment(text, node))
        if isinstance(node, ast.Name) and node.id in names:
            return names[node.id]
        if isinstance(node, ast.UnaryOp) and isinstance(node.op, (ast.USub, ast.UAdd)):
            value = read(node.operand)
            return -value if isinstance(node.op, ast.USub) else value
        if isinstance(node, ast.BinOp) and type(node.op) in OPS:
            return OPS[type(node.op)](read(node.left), read(node.right))
        if isinstance(node, ast.Call) and isinstance(node.func, ast.Name) and not node.keywords:
            if node.func.id in functions and 1 <= len(node.args) <= 2:
                return functions[node.func.id](*(read(arg) for arg in node.args))
        raise ValueError("unsupported operation, literal or column")

    return read(ast.parse(text, mode="eval").body)


def expression(text, width, exact=False):
    names = {f"x_{i}": sp.Symbol(f"x_{i}") for i in range(width)}
    names.update(pi=sp.pi, E=sp.E)
    value = parse_formula(text, names, FUNCTIONS, sp.Rational if exact else sp.sympify)
    if not isinstance(value, sp.Expr) or value.has(sp.nan, sp.zoo, sp.oo, -sp.oo) or value.is_real is False:
        raise ValueError("expression is not a finite real scalar on any valid input")
    return value


def submission_expression(text, width):
    """Expand SDK function aliases without cancelling any factors or domain restrictions."""
    expression(text, width)
    original = text.strip().replace("^", "**")
    def emit(node):
        if isinstance(node, (ast.Name, ast.Constant)):
            return ast.get_source_segment(original, node)
        if isinstance(node, ast.UnaryOp):
            return "(" + ("-" if isinstance(node.op, ast.USub) else "+") + emit(node.operand) + ")"
        if isinstance(node, ast.BinOp):
            op = {ast.Add:"+", ast.Sub:"-", ast.Mult:"*", ast.Div:"/", ast.Pow:"**"}[type(node.op)]
            return "(" + emit(node.left) + op + emit(node.right) + ")"
        args = [emit(a) for a in node.args]
        if node.func.id == "log1p":
            argument = node.args[0]
            if (isinstance(argument, ast.Call) and isinstance(argument.func, ast.Name)
                    and argument.func.id in ("abs", "Abs") and len(argument.args) == 1):
                # z >= 0: sinh(log(1+z)) = z*(1/2+1/(2*(1+z))).
                # This ordering neither loses tiny z in 1+z nor squares large z.
                # A general signed argument cannot use this domain extension.
                z = args[0]
                return "asinh((" + z + ")*(0.5+0.5/(1+(" + z + "))))"
            return "log(1+(" + args[0] + "))"
        if node.func.id == "expm1":
            return "(exp(" + args[0] + ")-1)"
        name = "Abs" if node.func.id == "abs" else node.func.id
        return name + "(" + ",".join(args) + ")"
    return emit(ast.parse(original, mode="eval").body)


def predict(text, x):
    """Preserve the operation order of the fitted expression, including domain failures."""
    variables = {f"x_{i}": x[:, i] for i in range(x.shape[1])}
    functions = {k: getattr(np, k) for k in ("sin","cos","tan","log","exp","sqrt","tanh","sinh","cosh",
                                               "arcsinh","arccosh","arctan","abs","sign","log1p","expm1")}
    functions.update(Abs=np.abs, asinh=np.arcsinh, acosh=np.arccosh, atan=np.arctan,
                     cot=lambda a: 1 / np.tan(a),
                     log=lambda a, base=None: np.log(a) if base is None else np.log(a)/np.log(base))
    variables.update(pi=np.pi, E=np.e)
    with np.errstate(all="ignore"):
        return np.broadcast_to(parse_formula(text, variables, functions, np.float64), (len(x),))
