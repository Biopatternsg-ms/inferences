:- style_check(-discontiguous).
:- use_module(library(http/json)).
:- consult('{obj_file}').
:- consult('{kb_file}').

restrictions_start_ligand(A, B) :-
    {start_first_roles},
    {start_second_roles},
    A \= B.

inicio_rule(A, E, B) :-
    event(A, E, B),
    member(E, [association, bind]),
    restricted_obj(A),
    restricted_obj(B),
    restrictions_start_ligand(A, B).

final_rule(A, E, B) :-
    event(A, E, B),
{closing_filter}    member(E, [association, negative_correlation, inhibit, inhibition, positive_correlation, bind, cause, stimulate, stimulation, prevent, prevention]),
    restricted_obj(A),
    restricted_obj(B),
    {end_first_roles},
    {end_second_roles},
    A \= B.

intermedios_rule(A, E, B) :-
    event(A, E, B),
    member(E, [association]),
    restricted_obj(A),
    restricted_obj(B),
    {intermediate_first_roles},
    {intermediate_second_roles},
    A \= B.

evento_especial_rule(A, E, B) :-
    event(A, E, B),
    restricted_obj(A),
    restricted_obj(B),
    member(E, [association, negative_correlation, inhibit, inhibition, positive_correlation, bind, cause, stimulate, stimulation, prevent, prevention]).

final_especial_rule(A, E, B) :-
    event(A, E, B),
    restricted_obj(A),
    restricted_obj(B),
    member(E, [association, negative_correlation, inhibit, inhibition, positive_correlation, bind, cause, stimulate, stimulation, prevent, prevention]).

dump_list(File, List) :-
    open(File, write, S, [encoding(utf8)]),
    json_write(S, List, [width(0)]),
    close(S).

run :-
    findall([A, E, B], inicio_rule(A, E, B), Inicios),
    dump_list('{inicios_file}', Inicios),
    findall([A, E, B], final_rule(A, E, B), Finales),
    dump_list('{finales_file}', Finales),
    findall([A, E, B], intermedios_rule(A, E, B), Intermedios),
    dump_list('{intermedios_file}', Intermedios),
    findall([A, E, B], evento_especial_rule(A, E, B), EvEsp),
    dump_list('{ev_esp_file}', EvEsp),
    findall([A, E, B], final_especial_rule(A, E, B), FinEsp),
    dump_list('{fin_esp_file}', FinEsp),
    halt.

:- initialization(run, main).
